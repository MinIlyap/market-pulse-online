# Как сохранить избранное после перезапуска?

## Как Java находит PostgreSQL

```text
META-INF/services/java.sql.Driver
└── org.postgresql.Driver
```

```java
DriverManager.drivers().forEach(driver ->
        System.out.println(driver.getClass().getName()));
```

## Сколько соединений открывает приложение?

`ConnectionDemo.main` трижды выполняет один запрос и выводит идентификатор серверной сессии.

```sql
SELECT pg_backend_pid();
```

| Способ | Что покажут три вызова | Куда уходит соединение после close() |
| --- | --- | --- |
| DriverManager | Три разных PID | Серверная сессия закрывается |
| PGSimpleDataSource | Три разных PID | Серверная сессия закрывается |
| HikariDataSource, пул на одно соединение | Один PID три раза | Соединение возвращается в пул |

Если удерживать единственное соединение, второй вызов ждёт. В нашем демо через 500 мс он завершается по тайм-ауту. После возврата соединения следующий запрос проходит.

## Statement и PreparedStatement

| Что запрашиваем | Как передаём SQL | Что читаем из ResultSet |
| --- | --- | --- |
| PID серверной сессии | `createStatement().executeQuery("SELECT pg_backend_pid()")` | `getInt(1)` |
| Подходит ли тикер под префикс пользователя | `prepareStatement("SELECT starts_with(?, ?) AS matches")` | `getBoolean("matches")` |

```java
try (var select = connection.prepareStatement("SELECT starts_with(?, ?) AS matches")) {
    select.setString(1, "SBER");
    select.setString(2, "SB");
    try (var row = select.executeQuery()) {
        row.next();
        System.out.println(row.getBoolean("matches")); // true
    }
}
```

## Схема при старте

```mermaid
flowchart LR
    Config["repository=jdbc"] --> Pool["Один HikariDataSource на приложение"]
    Pool --> Schema["schema.sql в транзакции"]
    Schema --> S["subscriptions: ключ user_id + ticker"]
    Schema --> E["subscription_events: ссылка на подписку"]
```

`IF NOT EXISTS` позволяет повторить создание начальной схемы. Изменение существующей колонки требует отдельной миграции. В WAR драйвер лежит в `WEB-INF/lib`, его класс указан в конфигурации пула.

## Подписка и событие CREATED

```mermaid
flowchart TD
    Open["setAutoCommit(false)"] --> Insert["INSERT подписки ON CONFLICT DO NOTHING"]
    Insert -->|Новая строка| Event["INSERT события CREATED"]
    Insert -->|Подписка уже есть| Commit["commit"]
    Event -->|Успех| Commit
    Event -->|Ошибка| Rollback["rollback обеих записей"]
```

| Действие | Строк в subscriptions для пользователя и тикера | Строк в subscription_events |
| --- | ---: | ---: |
| Создать подписку | 1 | 1 |
| Отправить тот же POST повторно | 1 | 1 |
| При создании другой подписки запись события упала | 0 для новой подписки | 0 для новой подписки |

### Как увидеть откат

Для свободного тикера `FAIL` добавить ограничение в учебной базе и отправить `POST /subscribe` с `ticker=FAIL`.

```sql
ALTER TABLE subscription_events ADD CONSTRAINT demo_event_failure CHECK (ticker <> 'FAIL');
```

После запроса обе выборки пусты. Снять ограничение и повторить запрос.

```sql
SELECT * FROM subscriptions WHERE user_id = 'sergey' AND ticker = 'FAIL';
SELECT * FROM subscription_events WHERE user_id = 'sergey' AND ticker = 'FAIL';
ALTER TABLE subscription_events DROP CONSTRAINT demo_event_failure;
```

## Страница избранного

```sql
SELECT ticker FROM subscriptions
WHERE user_id = ? AND starts_with(ticker, ?)
ORDER BY ticker
LIMIT ? OFFSET ?;
```

| Механизм | Что меняет | Пример |
| --- | --- | --- |
| LIMIT / OFFSET в SQL | Какие строки попадут на страницу | Вторая страница по две строки: LIMIT 2 OFFSET 2 |
| fetchSize в pgJDBC | Сколько строк драйвер запрашивает за раз | CursorDemo: 10 000 строк, порции по 128, сумма 50 005 000 |

Для курсорного чтения в демо используются `setAutoCommit(false)`, `TYPE_FORWARD_ONLY` и положительный `setFetchSize`. После чтения страницы репозиторий возвращает соединение в пул. Цены для выбранных тикеров загружаются уже без открытого соединения с БД.

<details>
<summary>Оба метода JdbcSubscriptionRepository целиком</summary>

```java
@Override
public boolean subscribe(String userId, String ticker) {
    String insertSubscription = """
            INSERT INTO subscriptions (user_id, ticker) VALUES (?, ?)
            ON CONFLICT (user_id, ticker) DO NOTHING
            """;
    String insertEvent = """
            INSERT INTO subscription_events (user_id, ticker, event_type)
            VALUES (?, ?, 'CREATED')
            """;
    try (var connection = dataSource.getConnection()) {
        connection.setAutoCommit(false);
        try {
            boolean created;
            try (var insert = connection.prepareStatement(insertSubscription)) {
                insert.setString(1, userId);
                insert.setString(2, ticker);
                created = insert.executeUpdate() == 1;
            }
            if (created) {
                try (var event = connection.prepareStatement(insertEvent)) {
                    event.setString(1, userId);
                    event.setString(2, ticker);
                    event.executeUpdate();
                }
            }
            connection.commit();
            return created;
        } catch (SQLException failure) {
            try {
                connection.rollback();
            } catch (SQLException rollbackError) {
                failure.addSuppressed(rollbackError);
            }
            throw failure;
        }
    } catch (SQLException failure) {
        throw new IllegalStateException("Не удалось сохранить подписку", failure);
    }
}
```

```java
@Override
public List<String> find(String userId, String tickerPrefix, int offset, int limit) {
    String sql = """
            SELECT ticker
            FROM subscriptions
            WHERE user_id = ? AND starts_with(ticker, ?)
            ORDER BY ticker
            LIMIT ? OFFSET ?
            """;
    try (var connection = dataSource.getConnection();
            var select = connection.prepareStatement(sql)) {
        select.setString(1, userId);
        select.setString(2, tickerPrefix);
        select.setInt(3, limit);
        select.setInt(4, offset);
        var tickers = new ArrayList<String>();
        try (var result = select.executeQuery()) {
            while (result.next()) {
                tickers.add(result.getString("ticker"));
            }
        }
        return List.copyOf(tickers);
    } catch (SQLException failure) {
        throw new IllegalStateException("Не удалось прочитать подписки", failure);
    }
}
```

</details>
