# Market Pulse. Семинар 13

В IDE разбираем теорию, затем применяем её к избранному. На старте уже работают JSP, запись подписки в память, валидация, клиент котировок и фильтры. Вместе пишем один сервлет для чтения страницы и JDBC-репозиторий.

## Запуск

Из корня проекта соберите приложение и поднимите весь стенд:

```sh
docker compose up -d --build --wait
```

[Dockerfile](Dockerfile) собирает WAR и разворачивает его в Tomcat. В [общем Compose](compose.yaml) также описаны PostgreSQL и WireMock. Откройте [страницу избранного](http://localhost:8080/home) и войдите под учебной учётной записью `sergey` с паролем `seminar13`. На старте POST создаёт подписку, а на месте списка отображается HTTP 501 до реализации GET.

| Что открыть | Адрес или команда |
| --- | --- |
| Запросы из IDEA | [advanced/requests.http](advanced/requests.http) |
| Логи приложения | `docker compose logs -f app` |
| Журнал WireMock | http://localhost:8089/__admin/requests |
| Database в IDEA | `jdbc:postgresql://localhost:5432/marketpulse`, пользователь и пароль `marketpulse` |

## Итерация из IDEA

Для работы с локальным WAR нужны Maven и JDK 25. В терминале IDEA проверьте `mvn -version`. До занятия выполните первый запуск из раздела выше и один раз запустите [rebuild-app.sh](rebuild-app.sh), чтобы Maven скачал зависимости.

После реализации GET выполните из корня проекта:

```sh
./rebuild-app.sh
```

Скрипт собирает WAR локально. [Дополнительная конфигурация Compose](docker/compose.live.yaml) монтирует его в готовый образ Tomcat. При каждом вызове заново создаётся только контейнер приложения. Обновите `/home` и добавьте тикер снова, так как на этом этапе список хранится в памяти.

После реализации всех четырёх методов JDBC переключите хранилище и запустите ту же команду:

```sh
export MARKETPULSE_REPOSITORY=jdbc
./rebuild-app.sh
```

При старте JDBC-провайдер применяет [schema.sql](advanced/src/main/resources/schema.sql). Подпишитесь на бумагу, выполните `docker compose restart app` и после готовности Tomcat снова откройте страницу. PostgreSQL хранит подписки в именованном томе. Для возврата к первому этапу выполните `unset MARKETPULSE_REPOSITORY` и `./rebuild-app.sh`. После занятия остановите стенд командой `docker compose down`.

Полная контейнерная сборка по-прежнему доступна через `docker compose up -d --build --wait app`. Она удобна для первого запуска и работы без локального Maven.

Для подключения отладчика запустите стек с дополнительной конфигурацией и подключите в IDEA **Отладка Market Pulse** к `localhost:5005`:

```sh
docker compose -f compose.yaml -f docker/compose.debug.yaml up -d --build --wait
```

## Материалы для IDEA

[План семинара и чек-лист ведущего](<advanced/docs/materials/seminar13/План семинара.md>)

1. [Сервлеты](<advanced/docs/materials/seminar13/Сервлеты.md>)
2. [Трассировка и логирование](<advanced/docs/materials/seminar13/Трассировка и логирование.md>)
3. [JDBC](<advanced/docs/materials/seminar13/JDBC.md>)
4. [Java EE и Spring](<advanced/docs/materials/seminar13/Java EE и Spring.md>)


Стартовая ветка для группы - `seminar13`. Ветка ведущего - `seminar13_impl`. Во время занятия можно посмотреть готовые методы из текущего рабочего дерева:

```sh
git diff seminar13...seminar13_impl -- advanced/src/main/java
```
