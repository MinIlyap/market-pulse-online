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

После изменения Java-кода пересоберите сервис: `docker compose up -d --build --wait app`. После реализации JDBC переключите хранилище для оставшейся части занятия:

```sh
export MARKETPULSE_REPOSITORY=jdbc
docker compose up -d --build --wait app
```

При старте JDBC-провайдер применяет [schema.sql](advanced/src/main/resources/schema.sql). Для проверки сохранности подписок выполните `docker compose restart app`. После занятия выполните `docker compose down`; данные останутся в томе PostgreSQL. Чтобы вернуться к первому этапу, выполните `unset MARKETPULSE_REPOSITORY` и снова поднимите стек.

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
