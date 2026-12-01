# Market Pulse. Избранное в браузере

| Материал | Для чего открыть |
| --- | --- |
| [План семинара](<advanced/docs/materials/seminar13/План семинара.md>) | Этапы лайвкодинга и чек-лист ведущего |
| [Постановка](<advanced/docs/materials/seminar13/Постановка.md>) и [карта технологий](<advanced/docs/materials/seminar13/Карта технологий.md>) | Путь пользователя от кнопки до базы данных |
| [Сервлеты](<advanced/docs/materials/seminar13/Сервлеты в IDEA.md>) и [карточка котировки](<advanced/docs/materials/seminar13/Избранное из семинара 12.md>) | Две ручки, параллельная загрузка цен и частичный ответ |
| [JDBC](<advanced/docs/materials/seminar13/JDBC в IDEA.md>) | Соединения, подписка и событие в одной транзакции, чтение страницы |
| [HTTP-запросы для IDEA](advanced/requests.http) | Повтор подписки, ошибки ввода, фильтры, страницы и журнал поставщиков |

## Запуск в IDEA

Открыть корневой `pom.xml`, выбрать JDK 25 для проекта и Maven Runner. Поднять мок из корня репозитория и запустить конфигурацию **Market Pulse Tomcat**. Та же последовательность в терминале:

```sh
docker compose up -d quotes
mvn -f advanced/pom.xml package cargo:run
```

| Адрес или настройка | Значение |
| --- | --- |
| [Страница избранного](http://localhost:8080/home) | Логин `sergey`, пароль `seminar13`. До лайвкодинга запрос списка возвращает 501. |
| WireMock | http://localhost:8089 |
| PostgreSQL для второй части | `docker compose up -d --wait postgres` |
| Подключение из окна Database | `jdbc:postgresql://localhost:5432/marketpulse`, логин и пароль `marketpulse` |
| Провайдер репозитория | `repository=memory` или `repository=jdbc` в [marketpulse.properties](advanced/src/main/resources/marketpulse.properties) |

После изменения кода или встроенных properties перезапустить **Market Pulse Tomcat** для пересборки WAR. Для внешних настроек задать переменную среды `MARKETPULSE_CONFIG` с абсолютным путём к properties-файлу. При выборе JDBC приложение применит [schema.sql](advanced/src/main/resources/schema.sql).

## Отладка сервлета

Остановить обычный запуск. Запустить Tomcat с портом отладки, затем в IDEA выбрать **Отладка Market Pulse**.

```sh
mvn -f advanced/pom.xml package cargo:run '-Dtomcat.jvmargs=-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:5005'
```

В конце занятия остановить Tomcat и выполнить `docker compose down`. Подписки сохранятся в томе PostgreSQL.
