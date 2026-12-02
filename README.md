# Market Pulse. Семинар 13

В IDE разбираем теорию, затем применяем её к избранному. На старте уже работают JSP, запись подписки в память, валидация, клиент котировок и фильтры. Вместе пишем один сервлет для чтения страницы и JDBC-репозиторий.

## Запуск

Соберите WAR локально с Maven и JDK 25. В IDEA можно запустить фазу `package` в окне Maven или выполнить из корня проекта:

```sh
mvn clean package
```

Когда появится `advanced/target/market-pulse.war`, поднимите стенд из корня проекта:

```sh
docker compose up -d --build
```

Если уже запущен стенд со старым именем сервиса `quotes`, при этом обновлении добавьте к команде `--remove-orphans`, чтобы освободить порт 8089 для `quotes-api`.

[Dockerfile](Dockerfile) копирует готовый WAR в образ Tomcat как `/usr/local/tomcat/webapps/ROOT.war`. [Compose](compose.yaml) запускает приложение, PostgreSQL и WireMock. Tomcat обращается к WireMock по адресу `http://quotes-api:8080`. После `up -d` Tomcat ещё может разворачивать приложение. Готовность видна по запросу авторизации на [странице избранного](http://localhost:8080/home). Войдите под учебной учётной записью `sergey` с паролем `seminar13`. В стартовой ветке POST создаёт подписку, а на месте списка отображается HTTP 501 до реализации GET.

| Что открыть | Адрес или команда |
| --- | --- |
| Запросы из IDEA | [advanced/requests.http](advanced/requests.http) |
| Логи приложения | `docker compose logs -f app` |
| Журнал WireMock | http://localhost:8089/__admin/requests |
| Database в IDEA | `jdbc:postgresql://localhost:5432/marketpulse`, пользователь и пароль `marketpulse` |

## Итерация из IDEA

После изменения Java-кода или JSP снова соберите WAR в IDEA. Когда Maven закончит, из корня проекта выполните:

```sh
./rebuild-app.sh
```

[Скрипт](rebuild-app.sh) проверяет наличие WAR и обновляет только сервис `app`. Когда WAR изменился, Docker пересобирает слой с архивом, а Compose пересоздаёт контейнер приложения. Обновите `/home` и добавьте тикер снова, так как на этом этапе список хранится в памяти.

После реализации четырёх методов JDBC соберите обновлённый WAR. Затем переключите хранилище и запустите приложение:

```sh
export MARKETPULSE_REPOSITORY=jdbc
./rebuild-app.sh
```

При старте JDBC-провайдер применяет [schema.sql](advanced/src/main/resources/schema.sql). Подпишитесь на бумагу, выполните `docker compose restart app` и после готовности Tomcat снова откройте страницу. PostgreSQL хранит подписки в именованном томе. Для возврата к первому этапу выполните `unset MARKETPULSE_REPOSITORY` и `./rebuild-app.sh`. После занятия остановите стенд командой `docker compose down`.

Для первого запуска сразу в режиме JDBC поднимите PostgreSQL командой `docker compose up -d postgres`. Когда база начнёт принимать подключения, следующие команды запустят весь стенд:

```sh
export MARKETPULSE_REPOSITORY=jdbc
docker compose exec postgres pg_isready -h 127.0.0.1 -U marketpulse -d marketpulse && docker compose up -d --build
```

Для отладки соберите WAR, выберите дополнительную конфигурацию Compose и подключите в IDEA **Отладка Market Pulse** к `localhost:5005`. Пока переменная задана в этом терминале, `./rebuild-app.sh` тоже запускает Tomcat с отладчиком.

```sh
export COMPOSE_FILE=compose.yaml:docker/compose.debug.yaml
docker compose up -d --build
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
