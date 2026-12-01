# JDBC

## JDBC, ORM и JPA

| Понятие | Кто описывает запрос и результат |
| --- | --- |
| JDBC | Java SE задаёт API для SQL. Разработчик пишет запрос, связывает параметры и читает строки результата. |
| ORM | Объекты и их связи отображаются на таблицы и строки. ORM может сама сформировать SQL и отслеживать изменения объектов. |
| JPA (Jakarta Persistence) | Стандарт для работы с сущностями и контекстом персистентности. Провайдер, например Hibernate ORM, реализует контракт и при работе с реляционной БД обычно использует JDBC. |

## От JDBC URL до базы

```text
postgresql-*.jar
└── META-INF/services/java.sql.Driver
    └── org.postgresql.Driver
```

JDBC-драйвер предоставляет реализацию для конкретной СУБД. При инициализации `DriverManager` находит доступных провайдеров через SPI. По URL подходящий драйвер открывает соединение и общается с сервером по его протоколу. Вызов ниже показывает драйверы, доступные вызывающему коду.

```java
DriverManager.drivers().forEach(driver ->
        System.out.println(driver.getClass().getName()));
```

## Основные интерфейсы

```mermaid
flowchart LR
    DM["java.sql.DriverManager"] -->|Выбирает по URL| D["Driver"]
    D -->|connect| C["Connection"]
    DS["javax.sql.DataSource"] -->|getConnection| C
    C -->|createStatement| S["Statement"]
    C -->|prepareStatement| P["PreparedStatement"]
    P -->|Расширяет| S
    S -->|executeQuery| R["ResultSet"]
```

У `Connection` граница транзакции. У `Statement` запрос и параметры исполнения. У `ResultSet` текущая строка и методы чтения колонок. `try-with-resources` закрывает их в обратном порядке.

## Как получить соединение

**1. DriverManager.** В месте подключения известны URL и учётные данные. Для первого запроса этого достаточно.

```java
try (Connection c = DriverManager.getConnection(url, user, password)) {
    // Здесь доступны SQL и транзакция.
}
```

**2. DataSource.** Передадим репозиторию настроенный источник. Теперь конфигурация подключения находится в одном месте, а репозиторию достаточно вызова `dataSource.getConnection()`. `PGSimpleDataSource` при каждом вызове открывает новую серверную сессию. [Источники соединений pgJDBC](https://jdbc.postgresql.org/documentation/datasource/)

```java
var direct = new PGSimpleDataSource();
direct.setURL(url);
direct.setUser(user);
direct.setPassword(password);
```

**3. Пул HikariCP.** Открытие серверной сессии обходится дорого. Передадим тот же источник пулу и выдадим репозиторию пул как `DataSource`. Закрытие полученного соединения возвращает его пулу. Сам пул закрываем при остановке приложения.

```java
var config = new HikariConfig();
config.setDataSource(direct);
config.setMaximumPoolSize(1);
config.setConnectionTimeout(500);
var pool = new HikariDataSource(config);
```

| Наблюдение с `SELECT pg_backend_pid()` | Объяснение |
| --- | --- |
| Закрываем и снова открываем прямое соединение. PID меняется. | PostgreSQL создал новую сессию. |
| Заимствуем и возвращаем соединение из пула размером 1. PID повторяется. | Один серверный процесс обслуживает несколько последовательных клиентов пула. |
| Удерживаем единственное соединение и просим второе. | Через заданный `connectionTimeout` получим исключение. Вернув первое, сможем снова взять соединение. |

| Настройка HikariCP | Что ограничивает |
| --- | --- |
| `maximumPoolSize` | Число физических соединений, включая занятые и свободные |
| `minimumIdle` | Целевое минимальное количество свободных соединений |
| `connectionTimeout` | Время ожидания свободного соединения клиентом пула |
| `idleTimeout` | Время простоя лишнего свободного соединения, когда `minimumIdle < maximumPoolSize` |
| `maxLifetime` | Срок жизни соединения. Занятое соединение выводится из обращения после возврата. |

[Конфигурация HikariCP](https://github.com/brettwooldridge/HikariCP#configuration-knobs-baby)

## Как применяются миграции

| Подход | Пример | Что получаем | О чём придётся позаботиться |
| --- | --- | --- | --- |
| SQL при старте | Прочитать `schema.sql` из ресурсов и исполнить DDL в транзакции | Простой запуск и полный контроль над SQL | Повторный запуск, конкурентный старт и порядок изменений |
| Инструмент миграций | Flyway применяет `V1__create_book.sql`, затем `V2__add_title.sql`. Liquibase оформляет шаг как changeset в changelog. | История применения и порядок изменений | Поддержка файлов миграций и включение инструмента в развёртывание |

`CREATE TABLE IF NOT EXISTS` помогает повторно запустить начальный скрипт. Чтобы добавить колонку в уже созданную таблицу, потребуется `ALTER TABLE`. [Версионные миграции Flyway](https://documentation.red-gate.com/flyway/flyway-concepts/migrations/versioned-migrations)

## Как выполнить SQL и прочитать результат

| API | Когда подходит | Ограничение |
| --- | --- | --- |
| `Statement` | Фиксированный SQL, например `SELECT current_date` или DDL | Подстановка внешних значений через склейку строк допускает SQL-инъекции. |
| `PreparedStatement` | Запрос с параметрами, повторное выполнение с разными значениями | Плейсхолдеры обозначают значения. Названия таблиц, колонок и направление сортировки задаются в SQL. |

```java
try (var query = c.prepareStatement("SELECT title FROM books WHERE author = ?")) {
    query.setString(1, author);
    try (var rows = query.executeQuery()) {
        while (rows.next()) {
            System.out.println(rows.getString("title"));
        }
    }
}
```

`executeUpdate()` возвращает число изменённых строк. `setQueryTimeout(5)` задаёт ограничение времени выполнения в секундах. Несколько наборов параметров можно отправить через `addBatch()` и `executeBatch()`.

## Транзакция и изоляция

У нового JDBC-соединения по умолчанию включён autocommit. Для банковского перевода обе записи проводим в одной транзакции. Методы списания и зачисления используют одно соединение и проверяют число обновлённых строк. При ошибке второй операции откатываем первую.

```java
try (var c = dataSource.getConnection()) {
    c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
    c.setAutoCommit(false);
    try {
        debit(c, from, amount);
        credit(c, to, amount);
        c.commit();
    } catch (SQLException | RuntimeException e) {
        try {
            c.rollback();
        } catch (SQLException rollbackError) {
            e.addSuppressed(rollbackError);
        }
        throw e;
    }
}
```

| Уровень в PostgreSQL | Что увидит читатель, дважды выполнивший SELECT в одной транзакции |
| --- | --- |
| Read Committed | Каждый SELECT видит зафиксированные данные на начало этого запроса. Между чтениями результат может измениться. В PostgreSQL поведение Read Uncommitted совпадает с этим уровнем. |
| Repeatable Read | Оба чтения видят один снимок данных и собственные изменения транзакции. |
| Serializable | СУБД дополнительно выявляет зависимости, нарушающие последовательное выполнение. Одной из транзакций может понадобиться повтор целиком. |

[Изоляция транзакций в PostgreSQL](https://www.postgresql.org/docs/16/transaction-iso.html)

В Market Pulse новая подписка и событие о её создании записываются вместе. Если вставка события завершается ошибкой, после отката у пользователя не появляется подписка без истории создания.

## Курсор для большой выборки

Пусть запрос возвращает 10 000 строк. `LIMIT 128` уменьшает сам результат до 128 строк. Положительный `fetchSize` позволяет pgJDBC забирать из полного результата очередные порции. Для этого нужны открытая транзакция, один SELECT и чтение только вперёд. [Курсорное чтение в pgJDBC](https://jdbc.postgresql.org/documentation/query/#getting-results-based-on-a-cursor)

```java
// Внутри транзакции с выключенным autocommit.
try (var q = c.createStatement(ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
    q.setFetchSize(128);
    try (var rows = q.executeQuery("SELECT generate_series(1, 10000)")) {
        long sum = 0;
        while (rows.next()) {
            sum += rows.getInt(1);
        }
        System.out.println(sum); // 50 005 000
    }
}
```

## Что даёт JDBC

Разработчик выбирает SQL, границы транзакции и способ чтения результата. На нём остаются маппинг строк, закрытие ресурсов и преобразование ошибок для вызывающего кода. Spring JDBC берёт управление ресурсами на себя через `JdbcTemplate`. Запрос и правило маппинга по-прежнему описывает разработчик.
