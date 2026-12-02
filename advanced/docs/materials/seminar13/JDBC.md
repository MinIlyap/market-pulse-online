# JDBC

## JDBC, ORM и JPA

| Понятие | Кто отвечает за SQL и данные |
|---|---|
| JDBC | Приложение пишет SQL и читает строки результата. Драйвер реализует стандартные Java-интерфейсы и протокол конкретной БД. |
| ORM | Библиотека сопоставляет сущности с таблицами, может строить запросы и отслеживать изменения объектов. |
| JPA (Jakarta Persistence) | Стандарт работы с сущностями в Java. Например, Hibernate ORM реализует JPA и для реляционных БД обычно использует JDBC. |

## Как Java находит драйвер PostgreSQL?

```mermaid
flowchart LR
    J["JAR pgJDBC"] -->|"META-INF/services/java.sql.Driver"| D["org.postgresql.Driver"]
    A["Приложение"] -->|"getConnection(url, …)"| M["DriverManager"]
    M -->|"драйвер подходит для jdbc:postgresql:"| D
    D -->|"открывает соединение"| P[(PostgreSQL)]
```

При инициализации `DriverManager` ищет реализации `java.sql.Driver` через SPI. В JAR pgJDBC указан класс драйвера, а префикс JDBC URL позволяет выбрать его для подключения. [DriverManager](https://docs.oracle.com/en/java/javase/25/docs/api/java.sql/java/sql/DriverManager.html), [pgJDBC](https://jdbc.postgresql.org/documentation/use/)

## Как установить соединение с БД?

| Способ | Что получаем | Во что это обходится |
|---|---|---|
| `DriverManager.getConnection(url, user, password)` | Прямой вызов. Удобен для разовой операции. | В pgJDBC каждый вызов открывает физическое соединение и проходит аутентификацию. |
| `PGSimpleDataSource` | Настройки собраны в одном объекте. Репозиторий может принимать стандартный `DataSource`. | Каждое обращение к `getConnection()` по-прежнему открывает новое соединение. |
| `HikariDataSource` | Пул переиспользует открытые соединения. `close()` возвращает исправное соединение в пул. | Соединения занимают ресурсы БД даже в простое. Если весь пул занят, запрос ждёт. |

Два основных метода `javax.sql.DataSource` возвращают один и тот же JDBC-интерфейс. [DataSource](https://docs.oracle.com/en/java/javase/25/docs/api/java.sql/javax/sql/DataSource.html), [источники соединений pgJDBC](https://jdbc.postgresql.org/documentation/datasource/)

```java
Connection getConnection() throws SQLException;
Connection getConnection(String username, String password) throws SQLException;
```

![Два соединения заняты. Третий запрос ждёт, пока первый вернёт соединение в пул](images/jdbc-pool.png)

### Основные настройки HikariCP

В Market Pulse модуль Guice задаёт `jdbcUrl`, `username`, `password` и класс драйвера PostgreSQL. Свойство приложения `db.poolSize=4` передаётся в `HikariConfig.setMaximumPoolSize(4)`. В таблице приведены значения по умолчанию для версии проекта. В Java длительности задаются в миллисекундах. [Параметры HikariCP 7.0.2 на GitHub](https://github.com/brettwooldridge/HikariCP/blob/HikariCP-7.0.2/README.md#configuration-knobs-baby)

| Параметр | По умолчанию | За что отвечает |
|---|---|---|
| `maximumPoolSize` | 10 | Сколько физических соединений может открыть один пул, включая занятые и свободные. |
| `minimumIdle` | Равен `maximumPoolSize` | Сколько свободных соединений пул старается держать наготове в пределах общего лимита. |
| `connectionTimeout` | 30 с | Сколько вызов `getConnection()` ждёт свободное соединение. По истечении срока приложение получает `SQLException`. |
| `validationTimeout` | 5 с | Сколько может длиться проверка связи с БД. Значение должно быть меньше `connectionTimeout`. |
| `idleTimeout` | 10 мин | После какого простоя можно закрыть свободные соединения сверх `minimumIdle`. Действует при `minimumIdle < maximumPoolSize`. |
| `keepaliveTime` | 2 мин | Как часто пул проверяет свободное соединение, чтобы оно пережило простой. Интервал должен быть короче заданного срока жизни соединения. |
| `maxLifetime` | 30 мин | Через какое время пул выводит соединение из работы. Если оно занято, пул дождётся его возврата. |
| `autoCommit` | `true` | В каком режиме пул выдаёт соединение. По умолчанию каждая завершённая SQL-команда фиксируется отдельно. |
| `leakDetectionThreshold` | 0 (выключено) | Через какое время после выдачи пул запишет предупреждение, если приложение всё ещё держит соединение. Вернуть его в пул должен код приложения через `close()`. |

**Что увидит пятый запрос?** Если в Market Pulse заняты все четыре соединения, он продолжит работу, как только одно вернётся в пул. Если за 30 секунд ни одно не освободится, ошибка возникнет ещё до выполнения SQL.

## Откуда берутся таблицы?

| Способ | Как работает | Плюс | Минус |
|---|---|---|---|
| SQL вручную | Разработчик выполняет DDL в консоли каждого окружения. | Удобно быстро проверить новую схему. | Легко пропустить изменение в одном из окружений. |
| `schema.sql` на старте | Приложение выполняет один и тот же файл при запуске. | Новая БД сразу получает нужные таблицы. | Повторный запуск должен быть безопасным. Историю изменений придётся вести самим. |
| Flyway | Выполняет версионные миграции по порядку, например `V2__add_index.sql`. Сохраняет версии и контрольные суммы. | Видно, какой скрипт уже применён в каждом окружении. | SQL с особенностями PostgreSQL привязан к диалекту. |
| Liquibase | Хранит историю `changeset`. Изменения можно описать в SQL или через типовые операции, например `addColumn` в YAML. | Для типовых операций генерирует SQL под целевую СУБД. Можно добавить собственный SQL. | Нужно освоить формат. Специфичные для одной СУБД операции требуют отдельных условий или SQL. |

В режиме JDBC Market Pulse открывает соединение через `PGSimpleDataSource` и выполняет `schema.sql` при старте. `CREATE TABLE IF NOT EXISTS` допускает повторный запуск. Новую колонку в существующую таблицу добавит отдельный `ALTER TABLE`. [Версионные миграции Flyway](https://documentation.red-gate.com/flyway/flyway-concepts/migrations/versioned-migrations), [changeset в Liquibase](https://docs.liquibase.com/concepts/changelogs/changeset.html)

## Как выполнить SQL-запрос?

| Объект | За что отвечает | Основные методы |
|---|---|---|
| `Connection` | Сеанс работы с БД | `createStatement()` создаёт команду, `close()` освобождает соединение. |
| `Statement` | Выполнение текста SQL | `executeQuery(sql)` возвращает строки, `executeUpdate(sql)` для DML возвращает число изменённых строк. |
| `ResultSet` | Чтение результата по строкам | `next()` переходит на следующую строку, `getString()` и `getLong()` читают её колонки. |

```java
String sql = "SELECT ticker, count(*) AS subscribers FROM subscriptions GROUP BY ticker";
try (var connection = dataSource.getConnection();
     var statement = connection.createStatement();
     var rows = statement.executeQuery(sql)) {
    while (rows.next()) {
        counts.put(rows.getString("ticker"), rows.getLong("subscribers"));
    }
}
```

`try-with-resources` закрывает ресурсы в обратном порядке, в том числе при исключении. [Выполнение запросов в pgJDBC](https://jdbc.postgresql.org/documentation/query/)

### Что меняет PreparedStatement?

| Что меняется | Зачем |
|---|---|
| Текст команды и значения передаются отдельно. | Конкатенация ввода пользователя с SQL открывает путь к SQL-инъекции. Привязанное значение `?` драйвер обрабатывает как данные. |
| Один запрос можно выполнять с разными параметрами. | PostgreSQL может повторно использовать план. Это зависит от драйвера и выбора планировщика. |

```java
String sql = "SELECT ticker FROM subscriptions WHERE user_id = ? ORDER BY ticker";
try (var connection = dataSource.getConnection();
     var query = connection.prepareStatement(sql)) {
    query.setString(1, userId);
    try (var rows = query.executeQuery()) {
        while (rows.next()) {
            tickers.add(rows.getString("ticker"));
        }
    }
}
```

`?` подходит для значений. Динамическое имя колонки или направление сортировки выбирают из списка разрешённых вариантов. [PreparedStatement](https://docs.oracle.com/javase/tutorial/jdbc/basics/prepared.html), [подготовленные запросы в pgJDBC](https://jdbc.postgresql.org/documentation/server-prepare/#server-prepared-statements)

## Как управлять транзакциями через Connection?

| Режим | Где граница транзакции |
|---|---|
| `autoCommit = true` (по умолчанию) | Каждая завершённая команда фиксируется отдельно. После успешного первого `INSERT` ошибка во втором уже не отменит первую запись. |
| `connection.setAutoCommit(false)` | Несколько команд на одном соединении образуют транзакцию. После последней успешной операции приложение вызывает `commit()`. При ошибке вызывает `rollback()`. |

![Запись новой подписки и события в одной транзакции](images/jdbc-transaction.png)

Например, `subscription_events` допускает только событие `CREATED`. Если второй `INSERT` нарушит это ограничение, PostgreSQL переведёт транзакцию в состояние ошибки. Приложение вызывает `rollback()`, и обе записи отсутствуют. При разрыве соединения незавершённую транзакцию откатит сама БД. [Connection](https://docs.oracle.com/en/java/javase/25/docs/api/java.sql/java/sql/Connection.html), [транзакции в PostgreSQL](https://www.postgresql.org/docs/16/tutorial-transactions.html)

### Как прочитать большую выборку?

| Задача | Как получить данные | Особенность |
|---|---|---|
| Открыть страницу по номеру | `WHERE user_id = ? ORDER BY ticker LIMIT ? OFFSET ?` | Отдельный `SELECT` на страницу. База обрабатывает и пропущенные строки. |
| Показать следующую страницу | `WHERE user_id = ? AND ticker > ? ORDER BY ticker LIMIT ?` | Отдельный `SELECT` после последнего тикера. В списке одного пользователя тикер уникален, поэтому граница страницы однозначна. |
| Перебрать все строки за один проход | Один `SELECT`, `setFetchSize(128)` до выполнения, затем `rows.next()` | pgJDBC забирает данные порциями, пока транзакция и соединение открыты. |

```mermaid
sequenceDiagram
    participant A as Приложение
    participant D as pgJDBC
    participant P as PostgreSQL
    A->>D: executeQuery()
    D->>P: SELECT, первые 128 строк
    P-->>D: До 128 строк
    loop Пока остались данные
        A->>D: next(), обработка строк текущей порции
        D->>P: Порция закончилась, продолжить с курсора
        P-->>D: Следующая порция
    end
    A->>D: Закрыть ResultSet и завершить транзакцию
```

По умолчанию pgJDBC загружает весь результат сразу. Для чтения порциями нужны выключенный autocommit, один SQL-оператор, `TYPE_FORWARD_ONLY` и положительный `fetchSize`. Если складывать все прочитанные строки в список, он всё равно займёт память под всю выборку. [Курсорное чтение в pgJDBC](https://jdbc.postgresql.org/documentation/query/#getting-results-based-on-a-cursor), [LIMIT и OFFSET](https://www.postgresql.org/docs/16/queries-limit.html)

## Плюсы и минусы JDBC

| Плюсы | Минусы |
|---|---|
| SQL виден целиком. Фильтрацию и агрегации можно выполнить на стороне БД. | Параметры запроса и поля результата приходится связывать с Java-типами вручную. |
| Одни и те же JDBC-интерфейсы работают с разными драйверами. | Диалекты SQL различаются. Например, `ON CONFLICT` потребует проверки при смене СУБД. |
| Код задаёт границы транзакции и размер порции при чтении. | Закрытие ресурсов, откат и обработка `SQLException` повторяются в репозиториях. |

В Spring `JdbcTemplate` берёт на себя управление JDBC-ресурсами и преобразование `SQLException`. SQL и правила преобразования строк остаются в репозитории. [Spring JDBC](https://docs.spring.io/spring-framework/reference/data-access/jdbc/core.html)
