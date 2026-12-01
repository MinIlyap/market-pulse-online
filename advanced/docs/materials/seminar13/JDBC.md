# JDBC

## JDBC, ORM и JPA

| Понятие                   | Кто описывает запрос и результат                                                                                                            |
|---------------------------|---------------------------------------------------------------------------------------------------------------------------------------------|
| JDBC                      | Java SE задаёт API для SQL. Разработчик пишет запрос, связывает параметры и читает строки результата.                                       |
| ORM                       | Библиотека отображает объекты и их связи на таблицы и строки. Она может формировать SQL и отслеживать изменения объектов.                   |
| JPA (Jakarta Persistence) | Стандарт управления сущностями. Провайдер, например Hibernate ORM, реализует контракт и при работе с реляционной БД обычно использует JDBC. |

## От JDBC URL до базы

JDBC-драйвер знает протокол конкретной СУБД. При инициализации `DriverManager` находит доступных провайдеров через SPI.
В JAR-файле pgJDBC для этого есть запись.

```text
META-INF/services/java.sql.Driver
    org.postgresql.Driver
```

Метод `DriverManager.getConnection(url, user, password)` передаёт URL зарегистрированным драйверам. Драйвер PostgreSQL
распознаёт префикс `jdbc:postgresql:` и устанавливает
соединение. [Драйвер PostgreSQL и JDBC URL](https://jdbc.postgresql.org/documentation/use/)

## Как получить соединение

| Способ                               | Что происходит при подключении                                                                                        |
|--------------------------------------|-----------------------------------------------------------------------------------------------------------------------|
| `DriverManager.getConnection(...)`   | Драйвер получает URL и учётные данные. Открывается физическое соединение.                                             |
| `PGSimpleDataSource.getConnection()` | Настройки собраны в одном объекте. Каждый вызов открывает новое соединение.                                           |
| `HikariDataSource.getConnection()`   | Пул выдаёт свободное соединение или открывает новое в пределах лимита. После `close()` соединение возвращается в пул. |

Репозиторию достаточно интерфейса `javax.sql.DataSource`. Конфигурация приложения определяет, какой источник передать в
конструктор. HikariCP ограничивает общее число соединений через `maximumPoolSize`, а время ожидания свободного
соединения через
`connectionTimeout`. [Источники соединений pgJDBC](https://jdbc.postgresql.org/documentation/datasource/)
и [параметры HikariCP](https://github.com/brettwooldridge/HikariCP#configuration-knobs-baby)

```java
var direct = new PGSimpleDataSource();
direct.setURL(url);
direct.setUser(user);
direct.setPassword(password);

var config = new HikariConfig();
config.setDataSource(direct);
var pool = new HikariDataSource(config);
```

Для запроса через `direct` и через `pool` код репозитория будет одинаковым. Сам пул создаём при старте приложения и
закрываем при остановке.

## Как подготовить схему

При старте JDBC-версии Market Pulse приложение выполняет `schema.sql`. Команда `CREATE TABLE IF NOT EXISTS` позволяет
повторить запуск и сохранить подписки. Если добавить колонку в исходный `CREATE TABLE`, уже существующая таблица сама не
изменится. Для такого изменения нужен `ALTER TABLE`.

| Подход                   | Как узнать, что применилось                                                        |
|--------------------------|------------------------------------------------------------------------------------|
| Один SQL-файл при старте | Проверяем схему БД. Повторный запуск и порядок изменений обеспечивает разработчик. |
| Flyway или Liquibase     | Инструмент ведёт историю применённых миграций и выполняет следующие по порядку.    |

## Как выполнить SQL и прочитать результат

| API                 | Для чего подходит                                                                                                                                   |
|---------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------|
| `Statement`         | Фиксированный SQL, например DDL из ресурсов приложения.                                                                                             |
| `PreparedStatement` | Команды с параметрами. Привязанное значение остаётся данными, даже если внутри есть кавычки. Это защищает от SQL-инъекции через значение параметра. |

Имена колонок и направление сортировки входят в текст SQL. Если пользователь выбирает порядок, приложение сопоставляет
разрешённый вариант с заранее заданным фрагментом
SQL. [Параметры PreparedStatement](https://docs.oracle.com/javase/tutorial/jdbc/basics/prepared.html)

```java
String sql = "SELECT ticker FROM subscriptions WHERE user_id = ? ORDER BY ticker";
try (Connection c = dataSource.getConnection();
     PreparedStatement query = c.prepareStatement(sql)) {
    query.setString(1, userId);
    try (ResultSet rows = query.executeQuery()) {
        while (rows.next()) {
            tickers.add(rows.getString("ticker"));
        }
    }
}
```

Для `SELECT` метод `executeQuery()` возвращает `ResultSet`. Чтобы прочитать первую строку, вызываем `next()`. Для
`INSERT`, `UPDATE` и `DELETE` метод `executeUpdate()` возвращает число изменённых строк. `try-with-resources` закрывает
ресурсы в обратном порядке, в том числе при исключении.

## Как сохранить два изменения вместе

Пользователь добавляет тикер. Одна запись сохраняет подписку, другая добавляет событие в её историю. Эти операции должны
либо обе сохраниться, либо обе отмениться.

```mermaid
flowchart TD
    DS["DataSource.getConnection"] --> C["Connection: setAutoCommit(false)"]
    C --> P["PreparedStatement: записать подписку"]
    P -->|executeUpdate, новая подписка| E["PreparedStatement: записать событие"]
    P -->|уже была| Commit["Connection.commit"]
    E -->|executeUpdate, успех| Commit
    P -->|ошибка| R["Connection.rollback"]
    E -->|ошибка| R
```

По умолчанию JDBC фиксирует каждую команду отдельно. Для одной транзакции берём **одно соединение**, отключаем
autocommit и передаём его обеим операциям. Если вставка события завершается ошибкой, `rollback()` отменяет и вставку
подписки. Если пользователь уже подписан, повторный запрос сохраняет прежнюю подписку и историю.

## Для самостоятельного чтения. Курсор для большой выборки

Пусть запрос возвращает 10 000 строк. `LIMIT 128` уменьшает результат до 128 строк. Положительный `fetchSize` позволяет
pgJDBC забирать из полного результата очередные порции. Для этого нужны открытая транзакция, один SELECT и чтение только
вперёд. [Курсорное чтение в pgJDBC](https://jdbc.postgresql.org/documentation/query/#getting-results-based-on-a-cursor)

```java
// Внутри транзакции с отключённым autocommit.
try (PreparedStatement query = c.prepareStatement("SELECT ticker FROM subscriptions")) {
    query.setFetchSize(128);
    try (ResultSet rows = query.executeQuery()) {
        while (rows.next()) {
            consume(rows.getString("ticker"));
        }
    }
}
```

## Что даёт JDBC

Разработчик выбирает SQL, границы транзакции и способ чтения результата. На нём остаются маппинг строк, закрытие
ресурсов и преобразование ошибок для вызывающего кода. Spring JDBC берёт управление ресурсами на себя через
`JdbcTemplate`. Запрос и правило маппинга по-прежнему описывает разработчик.
