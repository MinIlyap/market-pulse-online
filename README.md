# Market Pulse. Семинар 13

В IDE разбираем теорию, затем применяем её к избранному. На старте уже работают JSP, запись подписки в память, валидация, клиент котировок и фильтры. Вместе пишем один сервлет для чтения страницы и JDBC-репозиторий.

## Запуск

Соберите WAR локально с Maven и JDK 25. В IDEA можно запустить фазу `package` в окне Maven или выполнить из корня проекта:

```sh
mvn clean package
```

Когда появится `advanced/target/market-pulse.war`, опубликуйте его и поднимите стенд из корня проекта:

```sh
./rebuild-app.sh
```

Если в этом проекте ещё работает старый сервис `quotes`, для первого запуска используйте `COMPOSE_REMOVE_ORPHANS=true ./rebuild-app.sh`. Compose удалит устаревший контейнер и освободит порт 8089 для `quotes-api`.

[Скрипт](rebuild-app.sh) публикует архив в `docker/webapps/ROOT.war` и выполняет `docker compose up -d`. [Docker Compose](docker-compose.yaml) подключает каталог к `/usr/local/tomcat/webapps` в готовом образе Tomcat и запускает PostgreSQL и WireMock. Из контейнера Tomcat WireMock доступен по адресу `http://quotes-api:8080`.

Когда Tomcat развернёт архив, на [странице избранного](http://localhost:8080/home) появится запрос авторизации. Войдите под учебной учётной записью `sergey` с паролем `seminar13`. В стартовой ветке POST создаёт подписку, а чтение списка возвращает HTTP 501 до реализации GET.

| Что открыть | Адрес или команда |
| --- | --- |
| Запросы из IDEA | [advanced/requests.http](advanced/requests.http) |
| Логи приложения | `docker compose logs -f app` |
| Журнал WireMock | http://localhost:8089/__admin/requests |
| Database в IDEA | `jdbc:postgresql://localhost:5432/marketpulse`, пользователь и пароль `marketpulse` |

## Итерация из IDEA

После изменения Java-кода или JSP снова соберите WAR в IDEA и выполните `./rebuild-app.sh`. Если стек уже работает с теми же настройками, Tomcat подхватит новую версию в том же контейнере.

Для показа горячего развёртывания можно вручную заменить архив и открыть журнал Tomcat. Обе команды выполняются из корня проекта.

```sh
cp advanced/target/market-pulse.war docker/webapps/ROOT.war.tmp && mv -f docker/webapps/ROOT.war.tmp docker/webapps/ROOT.war
docker compose logs -f app
```

Благодаря атомарному переименованию Tomcat видит уже полностью скопированный архив. Через несколько секунд в логе появятся сообщения о повторном развёртывании корневого приложения. Его состояние в памяти сбросится. Добавьте тикер снова и откройте список. Реализованный `GET /subscriptions` вернёт `200` с карточками.

После реализации четырёх методов JDBC соберите обновлённый WAR. Затем переключите хранилище и запустите приложение:

```sh
export MARKETPULSE_REPOSITORY=jdbc
./rebuild-app.sh
```

При старте JDBC-провайдер применяет [schema.sql](advanced/src/main/resources/schema.sql). Подпишитесь на бумагу, выполните `docker compose restart app` и после готовности Tomcat снова откройте страницу. PostgreSQL хранит данные в `./docker/pgdata` на хосте. Compose подключает этот каталог к `/var/lib/postgresql/data` в контейнере. Подписки сохраняются и после `docker compose down`. Для возврата к первому этапу выполните `unset MARKETPULSE_REPOSITORY` и `docker compose up -d app`.

Для первого запуска сразу в режиме JDBC соберите WAR и поднимите PostgreSQL командой `docker compose up -d postgres`. Когда база начнёт принимать подключения, следующие команды опубликуют WAR и запустят весь стенд:

```sh
export MARKETPULSE_REPOSITORY=jdbc
docker compose exec postgres pg_isready -h postgres -U marketpulse -d marketpulse && ./rebuild-app.sh
```

## Отладка в IDEA

После запуска стенда выберите **Отладка Market Pulse** и нажмите **Debug**. IDEA подключается к JVM Tomcat по адресу `localhost:5005`. Docker публикует порт отладки на всех сетевых интерфейсах хоста. Поставьте точку останова в `SubscribeServlet.doPost()` и отправьте `POST /subscribe` из [HTTP-клиента IDEA](advanced/requests.http).

Если в этом терминале осталась переменная `COMPOSE_FILE` от прежней настройки отладки, перед запуском выполните `unset COMPOSE_FILE`.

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
