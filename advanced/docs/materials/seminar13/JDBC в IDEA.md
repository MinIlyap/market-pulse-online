# JDBC в IDEA

## 65-75 минут. Куда исчезло избранное?

Подпишитесь на SBER в режиме памяти, проверьте список, перезапустите Tomcat и откройте его снова. На старте `MemoryRepositoryProvider` создаёт новый `InMemorySubscriptionRepository`. Поставьте брейкпоинт в `open` и посмотрите, когда это происходит.

Из корня проекта выполните `docker compose up -d --wait postgres`. В окне **Database** IDEA добавьте PostgreSQL с URL `jdbc:postgresql://localhost:5432/marketpulse`. В Compose и настройках занятия логин и пароль одинаковы, `marketpulse`. Нажмите **Test Connection**, откройте SQL-консоль, выполните запрос.

```sql
SELECT current_database(), current_user, pg_backend_pid();
```

Запустите `ConnectionDemo.main` из модуля advanced. Поставьте брейкпоинт на первом `DriverManager.getConnection`. В **External Libraries** откройте JAR PostgreSQL, внутри найдите `META-INF/services/java.sql.Driver` и имя `org.postgresql.Driver`. Сопоставьте эту запись с файлом `META-INF/services/academy.marketpulse.storage.RepositoryProvider` в нашем приложении. Кто ищет JDBC-драйвер? Кто выбирает, где хранится избранное?

## 75-85 минут. Соединения и схема

1. Продолжите `ConnectionDemo` до конца. У трёх последовательных запросов через `DriverManager` разные PID. `PGSimpleDataSource` позволяет передать источник соединений в конструктор репозитория и тоже открывает новую серверную сессию при каждом вызове.
2. У HikariCP в примере `maximumPoolSize=1`. При последовательном получении и закрытии соединения PostgreSQL сообщает один PID. Задержитесь в отладчике на втором вызове `pool.getConnection()`, когда `held` ещё открыт. Через 500 мс ожидание заканчивается исключением. После выхода из блока `held` тот же PID доступен следующему клиенту. У приложения свой пул с размером из настроек. [HikariCP](https://github.com/brettwooldridge/HikariCP#configuration-knobs-baby) и [источники соединений pgJDBC](https://jdbc.postgresql.org/documentation/datasource/).
3. В `marketpulse.properties` замените `repository=memory` на `repository=jdbc` и перезапустите Tomcat. При изменении properties внутри WAR сначала пересоберите и повторно разверните WAR. В `JdbcRepositoryProvider.open` создаётся один пул на приложение. Для HikariCP явно указан класс `org.postgresql.Driver`, поскольку драйвер лежит внутри WAR в `WEB-INF/lib`, и Tomcat при инициализации `DriverManager` может его не видеть. На старте `applySchema` выполняет `schema.sql` внутри транзакции. При одновременном запуске второй экземпляр ждёт транзакционную блокировку PostgreSQL с тем же ключом. При остановке приложения `Storage.close()` закрывает пул.
4. Обновите список таблиц в Database. В `subscriptions` составной первичный ключ запрещает повторную подписку одного пользователя на один тикер. В `subscription_events` внешний ключ связывает событие с подпиской. Перезапустите Tomcat, проверьте обе таблицы. `IF NOT EXISTS` позволяет повторить начальную миграцию. Для будущих изменений колонок понадобится история версий схемы.

## 85-105 минут. Два метода репозитория

Откройте `JdbcSubscriptionRepository`. Продуктовый сценарий и сигнатуры уже знакомы по реализации в памяти. Для первого метода нужны `java.sql.SQLException`, для второго также `java.util.ArrayList`. IDEA может добавить импорты через Alt+Enter.

### Запись подписки

Сначала вместе напишите первый INSERT с параметрами. Вызовите его дважды для одного пользователя и спросите, что вернёт `executeUpdate()` при повторе. Затем добавьте событие только для новой подписки и проведите обе записи через одно соединение с выключенным autocommit. Ниже весь метод для сверки.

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

Два одновременных POST проходят ту же проверку уникальности в PostgreSQL. Первый успешный запрос создаёт строку и событие, повтор возвращает `false`. На брейкпоинте перед `commit()` выполните SELECT из другой сессии IDEA и проверьте, когда станут видны обе строки.

### Проверка rollback

В SQL-консоли добавьте временное ограничение для тикера FAIL. На чистой учебной базе этот тикер свободен. Если вы уже проходили упражнение, выберите другой свободный тикер и замените FAIL во всех трёх шагах.

```sql
ALTER TABLE subscription_events
    ADD CONSTRAINT demo_event_failure CHECK (ticker <> 'FAIL');
```

Отправьте POST /subscribe для FAIL. Первый INSERT проходит, второй нарушает ограничение. На строке `connection.rollback()` посмотрите `failure.getSQLState()`, ожидаем `23514`. После завершения запроса проверьте в SQL-консоли обе таблицы. У обеих выборок ожидаем ноль строк.

```sql
SELECT * FROM subscriptions WHERE ticker = 'FAIL';
SELECT * FROM subscription_events WHERE ticker = 'FAIL';
```

Снимите ограничение. Повторите POST дважды для одного пользователя и снова выполните оба SELECT. В каждой таблице появится по одной строке.

```sql
ALTER TABLE subscription_events DROP CONSTRAINT demo_event_failure;
```

### Чтение страницы

Запишите запрос в SQL-консоли с конкретным пользователем и префиксом. Перенесите его в Java и передайте значения через параметры. `starts_with` проверяет буквальное начало строки. Порядок тикеров с разрешёнными ASCII-символами задаёт сортировка колонки `COLLATE "C"` в схеме. Есть ли смысл отправлять запрос котировок для тикера, который оказался за пределами выбранной страницы?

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

Проверьте пустой префикс, непустой префикс и вторую страницу. Во время запросов к поставщикам соединение уже вернулось в пул. Перезапустите Tomcat и убедитесь, что список сохранился.

Для автоматической проверки обоих методов откройте `JdbcSubscriptionRepositoryTest` и добавьте в **VM options** конфигурации JUnit `-Djdbc.practice=true`. Если БД отличается от локальной из Compose, передайте тот же внешний файл настроек, что использует приложение. Для каждого теста создаётся и удаляется своя схема. Тот же запуск из корня проекта выглядит так.

```sh
mvn -pl advanced -Dtest=JdbcSubscriptionRepositoryTest -Djdbc.practice=true test
```

## 105-110 минут. Как драйвер читает большую выборку

Запустите `CursorDemo.main`. PostgreSQL создаст 10 000 чисел через `generate_series`. Поставьте условный брейкпоинт в теле цикла на `rows == 128` и откройте в отладчике `ResultSet`. Результат читается вперёд, `fetchSize=128`, autocommit выключен, запрос содержит один SELECT. Драйвер получает следующую порцию по мере исчерпания предыдущей. Сумма всех значений равна 50 005 000. Измените `fetchSize` на 0 и сравните содержимое клиентского буфера на первой строке. Верните 128 после показа. [Курсорное чтение в pgJDBC](https://jdbc.postgresql.org/documentation/query/#getting-results-based-on-a-cursor).

Спросите, какую часть данных увидит клиент с `LIMIT 10`, и сколько строк обработает `CursorDemo` при `fetchSize=10`. Первый параметр ограничивает итоговую выборку, второй регулирует размер порции между PostgreSQL и драйвером.
