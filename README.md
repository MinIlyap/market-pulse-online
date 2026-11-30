# Market Pulse. Семинар 13

На прошлом семинаре мы собирали избранное из нескольких источников цен. Теперь у пользователя есть веб-страница. Он добавляет бумагу, видит её цену и рассчитывает найти ту же подписку после перезапуска сервиса. За одно занятие пройдём путь от кнопки в браузере до транзакции в PostgreSQL.

## Что открыть в IDEA

1. [Краткая постановка](<advanced/docs/materials/seminar13/Постановка.md>) и [план на 120 минут](<advanced/docs/materials/seminar13/План семинара.md>).
2. [Карта технологий](<advanced/docs/materials/seminar13/Карта технологий.md>) для вступления и финального разговора про Spring.
3. [Запросы к веб-приложению](advanced/requests.http), [разбор карточки котировки](<advanced/docs/materials/seminar13/Избранное из семинара 12.md>) и [сценарий лайвкодинга сервлетов](<advanced/docs/materials/seminar13/Сервлеты в IDEA.md>).
4. [Сценарий JDBC](<advanced/docs/materials/seminar13/JDBC в IDEA.md>) для перехода от памяти к PostgreSQL.

## До занятия

Откройте корневой pom.xml. Выберите JDK 25 для проекта и Maven Runner. Для запуска из терминала проверьте Java в выводе `mvn -v`. Команды ниже выполняются из корня репозитория.

```shell
docker compose up -d quotes
mvn clean verify
mvn -f advanced/pom.xml package cargo:run
```

В IDEA последнюю команду запускает конфигурация **Market Pulse Tomcat**. При первом запуске Maven скачает Tomcat. Перед занятием откройте [страницу избранного](http://localhost:8080/home) и войдите под учебной учётной записью `sergey` с паролем `seminar13`. JSP и форма уже работают. Сообщение с HTTP 501 на месте списка обозначает первый участок для лайвкодинга. Проверить готовую ручку с асинхронным ответом можно запросом `GET /demo/async`.

Чтобы ставить брейкпоинты внутри сервлета, остановите обычный запуск. Запустите Tomcat из терминала IDEA и подключите конфигурацию **Отладка Market Pulse**. Maven и Tomcat работают в разных JVM.

```shell
mvn -f advanced/pom.xml package cargo:run '-Dtomcat.jvmargs=-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:5005'
```

## Что пишем вместе

| В какой момент | Что меняем | Как увидеть результат |
| --- | --- | --- |
| Записываем подписку | `SubscriptionServlet.doPost` | Добавить `T` через форму. Первый POST вернёт 201, повторный 200. |
| Собираем избранное | `SubscriptionServlet.doGet`, `SubscriptionService.cards` | Сравнить карточки `GAZP`, `T`, `SBER` и `UNKNOWN`. При полном сбое источников остаётся тикер. |
| Подключаем базу | `JdbcSubscriptionRepository.subscribe` и `find` | Добавить подписку и перезапустить Tomcat. Подписка и единственное событие о создании остаются в БД. |

Tomcat разворачивает собранный WAR. После правок в исходниках остановите **Market Pulse Tomcat** и запустите конфигурацию заново. Для первых двух этапов выбирается провайдер `memory`.

Перед JDBC поднимите PostgreSQL через `docker compose up -d --wait postgres`. В окне Database используйте `jdbc:postgresql://localhost:5432/marketpulse`, пользователь и пароль `marketpulse`. В [настройках](advanced/src/main/resources/marketpulse.properties) поменяйте `repository=memory` на `repository=jdbc` и снова запустите приложение. При старте JDBC-провайдер применит [schema.sql](advanced/src/main/resources/schema.sql). Для настройки без пересборки ресурсов можно задать переменную среды `MARKETPULSE_CONFIG` с абсолютным путём к внешнему properties-файлу. В нём достаточно перечислить только переопределяемые ключи.

После реализации JDBC-методов выполните `mvn -Djdbc.practice=true verify` с запущенным PostgreSQL. Эти три проверки используют временные схемы и проверяют повторы, откат транзакции и постраничное чтение. В конце остановите Tomcat и выполните `docker compose down`. Данные PostgreSQL сохранятся в именованном томе.
