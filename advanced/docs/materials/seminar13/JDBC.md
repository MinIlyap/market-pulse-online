# JDBC

## JDBC, ORM и JPA

| Понятие | Кто отвечает за SQL и данные |
|---|---|
| JDBC | Приложение пишет SQL и читает строки результата. Драйвер реализует стандартные Java-интерфейсы и протокол конкретной БД. |
| ORM | Библиотека сопоставляет сущности с таблицами, может строить запросы и отслеживать изменения объектов. |
| JPA (Jakarta Persistence) | Стандарт работы с сущностями в Java. Например, Hibernate ORM реализует JPA и для реляционных БД обычно использует JDBC. |

## Как Java находит драйвер PostgreSQL?

`DriverManager` находит JDBC-драйверы через SPI. В JAR pgJDBC файл `META-INF/services/java.sql.Driver` содержит имя `org.postgresql.Driver`. Этот драйвер открывает соединения для URL вида `jdbc:postgresql://postgres/marketpulse`. [DriverManager](https://docs.oracle.com/en/java/javase/25/docs/api/java.sql/java/sql/DriverManager.html), [pgJDBC](https://jdbc.postgresql.org/documentation/use/)

## Соединение на запрос или пул?

| Вызов | Откуда берётся соединение |
|---|---|
| `DriverManager.getConnection(url, user, password)` | Драйвер PostgreSQL создаёт соединение. |
| `PGSimpleDataSource.getConnection()` | Каждый вызов открывает новое соединение с настройками из `DataSource`. |
| `HikariDataSource.getConnection()` | Пул выдаёт свободное соединение или открывает новое в пределах лимита. `close()` возвращает исправное соединение в пул. |

![Как рабочие потоки получают соединения через HikariCP и что происходит при исчерпании пула](images/jdbc-pool.png)

`maximumPoolSize` ограничивает число соединений с БД из одного пула, `connectionTimeout` ограничивает ожидание свободного соединения. Если потоки Tomcat одновременно запросят больше соединений, чем есть в пуле, часть потоков будет ждать. Репозиторий может принимать простой источник или пул через `javax.sql.DataSource`. [Источники соединений pgJDBC](https://jdbc.postgresql.org/documentation/datasource/), [параметры HikariCP](https://github.com/brettwooldridge/HikariCP#configuration-knobs-baby)

## Откуда берутся таблицы?

В режиме JDBC Market Pulse выполняет `schema.sql` при старте. `CREATE TABLE IF NOT EXISTS` допускает повторный запуск. Чтобы добавить колонку в существующую таблицу, потребуется `ALTER TABLE`.

Flyway и Liquibase ведут историю миграций в БД. При следующем запуске инструмент определяет, какие изменения ещё предстоит применить. [Flyway](https://documentation.red-gate.com/flyway/flyway-concepts/migrations/flyway-schema-history-table), [Liquibase](https://docs.liquibase.com/concepts/tracking-tables/databasechangelog-table.html)

## Как выполняется SQL?

| Объект | Роль |
|---|---|
| `Connection` | Соединение с БД и граница локальной транзакции |
| `Statement` | Выполняет готовый текст SQL, например фиксированный DDL |
| `PreparedStatement` | Отделяет параметры от текста команды. Введённое пользователем значение остаётся данными, даже если содержит кавычки |
| `ResultSet` | Курсор по строкам результата. Первый `next()` ставит его на первую строку, если она есть |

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

Параметр `?` защищает **значение** от SQL-инъекции. Для имени колонки или `ASC`/`DESC` нужен свой список разрешённых вариантов. `executeQuery()` возвращает строки, `executeUpdate()` для `INSERT`, `UPDATE` и `DELETE` возвращает число изменённых строк. `try-with-resources` закрывает ресурсы и при исключении. [PreparedStatement](https://docs.oracle.com/javase/tutorial/jdbc/basics/prepared.html)

## Что произойдёт при ошибке между двумя INSERT?

![Два изменения на одном соединении: фиксация подписки и события при успехе и откат при отказе](images/jdbc-transaction.png)

У нового JDBC-соединения включён autocommit. Для сохранения подписки и события в одной транзакции оба `INSERT` выполняются на одном соединении с `setAutoCommit(false)`. Если запись события отвергнута, `rollback()` отменяет и добавление подписки. При успехе `commit()` фиксирует оба изменения. [Транзакции в JDBC](https://docs.oracle.com/javase/tutorial/jdbc/basics/transactions.html)

**Изоляция в PostgreSQL.** Между двумя `SELECT` одной транзакции другая транзакция добавила подписку и выполнила `COMMIT`. При `READ COMMITTED` (по умолчанию) второй `SELECT` увидит новую строку. При `REPEATABLE READ` оба запроса читают один снимок. [Изоляция транзакций в PostgreSQL 16](https://www.postgresql.org/docs/16/transaction-iso.html)

**Большая выборка.** `LIMIT 128` ограничивает весь результат. `setFetchSize(128)` позволяет pgJDBC получать полный результат порциями. Для курсорного чтения нужны один SQL-запрос, выключенный autocommit и `ResultSet` с движением вперёд. [Курсорное чтение в pgJDBC](https://jdbc.postgresql.org/documentation/query/#getting-results-based-on-a-cursor)

## Плюсы и минусы JDBC

| Плюсы | Минусы |
|---|---|
| SQL виден целиком. Условия, сортировку и агрегации можно выполнить на стороне БД. | Значения параметров и поля каждой строки разработчик вручную связывает с Java-типами. |
| Одни и те же JDBC-интерфейсы работают с разными драйверами. | Диалекты SQL различаются. Например, PostgreSQL-выражение `ON CONFLICT` потребует проверки при смене СУБД. |
| Код точно задаёт границу транзакции и способ чтения больших результатов. | Закрытие ресурсов, откат и обработка `SQLException` повторяются в методах репозитория. |

Spring `JdbcTemplate` управляет JDBC-ресурсами и преобразует `SQLException` в исключения доступа к данным. SQL и правила преобразования строк остаются в репозитории. [Spring JDBC](https://docs.spring.io/spring-framework/reference/data-access/jdbc/core.html)
