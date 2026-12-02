# Почему Spring стал популярным?

## Что мешало разработчикам в эпоху J2EE?

В начале 2000-х даже небольшое бизнес-правило могло зависеть от целого сервера приложений. [Как был устроен J2EE эпохи EJB 2.x](https://habr.com/ru/articles/993682/)

| Масштаб проблемы | Что это значило для команды |
|---|---|
| Один компонент | Для сессионного EJB 2.x с удалённым доступом требовались класс бина, интерфейсы Home и Remote и XML-дескриптор. Всё это приходилось согласовывать. |
| Среда разработки и эксплуатации | Для проверки транзакций и прав доступа требовался настроенный EJB-контейнер. При выборе WebLogic команда также закладывала бюджет на промышленную лицензию. [Условия BEA WebLogic](https://docs.oracle.com/cd/E13222_01/wls/docs81b/pdf/install.pdf#page=70) |
| Архитектура приложения | Если бизнес-код сам искал зависимости через JNDI и опирался на службы контейнера, проверить правило отдельно или подставить другой репозиторий становилось трудно. |

![2002 - книга Рода Джонсона с прототипом, 2004 - Spring Framework 1.0, 2014 - Spring Boot 1.0](images/spring-history.png)

## Что предложил Spring Framework?

Сервис подписок получает репозиторий через конструктор. В приложении контейнер передаёт ему JDBC-реализацию, а в тесте можно передать реализацию в памяти и проверить одно правило обычным вызовом Java-метода.

```mermaid
flowchart LR
    container["IoC-контейнер Spring"] -->|собирает| service["Сервис подписок"]
    service -->|зависит от интерфейса| repo["Репозиторий подписок"]
    jdbc["JDBC-репозиторий"] -.->|реализует| repo
    memory["Репозиторий в памяти"] -.->|реализует| repo
```

- **IoC и DI.** Контейнер управляет созданием компонентов. Сервису достаточно знать контракт своей зависимости.
- **Транзакции и JDBC.** Уже в Spring 1.0 транзакцию можно было описать вокруг метода обычного Java-объекта, а работу с JDBC-ресурсами поручить `JdbcTemplate`.
- **Выбор технологий.** Команда могла использовать JDBC или Hibernate, развернуть веб-слой на Tomcat. Позже вокруг ядра выросли отдельные проекты, в том числе Spring Security и Spring Data. [Род Джонсон об истоках Spring](https://spring.io/blog/2006/11/09/spring-framework-the-origins-of-a-project-and-a-name/) и [анонс Spring Framework 1.0](https://spring.io/blog/2004/03/24/spring-framework-1-0-final-released/)

## Зачем понадобился Spring Boot?

Даже со Spring команде приходилось подбирать совместимые версии библиотек, связывать инфраструктурные компоненты и готовить сервер для запуска.

| Что требовалось для веб-сервиса | Что дал Spring Boot |
|---|---|
| Собрать совместимый набор библиотек | Стартер объединяет зависимости под задачу, а Boot управляет версиями поддерживаемых библиотек. |
| Настроить MVC и доступ к БД | Автоконфигурация учитывает библиотеки, свойства и уже объявленные бины. Например, при заданном JDBC URL и наличии драйвера Boot может создать `DataSource`. |
| Запустить приложение | Встроенный Tomcat можно упаковать вместе с кодом и запустить одной командой `java -jar app.jar`. [Анонс Spring Boot 1.0](https://spring.io/blog/2014/04/01/spring-boot-1-0-ga-released/) |

## Что будет с нашим GET /subscriptions?

**От запроса до JSON.** Пользователь открывает первую страницу избранного. В обоих вариантах действуют один фильтр авторизации, один сервис и те же правила пагинации.

| Шаг | Market Pulse на сервлетах | Вариант на Spring MVC |
|---|---|---|
| Найти обработчик | Tomcat выбирает `SubscriptionServlet` по пути и вызывает `service()`, затем `doGet()`. | Tomcat вызывает `DispatcherServlet`. Spring MVC находит метод контроллера с `@GetMapping("/subscriptions")`. |
| Получить пользователя и страницу | `request.getAttribute(USER_ID)` и разбор строк из `getParameter()`. | `@RequestAttribute(USER_ID)` и параметры метода с `@RequestParam`. |
| Вернуть карточки | `responses.write(response, 200, cards)`. | Метод `@RestController` возвращает `List<QuoteCard>`. Для JSON Spring MVC вызывает конвертер Jackson. |

Фрагмент метода контроллера. Логин в атрибут запроса уже положил фильтр Market Pulse.

```java
@GetMapping("/subscriptions")
List<QuoteCard> subscriptions(@RequestAttribute(USER_ID) String userId,
        @RequestParam(name = "ticker", defaultValue = "") String ticker,
        @RequestParam(name = "page", defaultValue = "0") int page,
        @RequestParam(name = "size", defaultValue = "10") int size) {
    var input = new PageInput(ticker, page, size);
    var error = validator.findError(input);
    if (error.isPresent()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, error.get());
    }
    return service.cards(userId, input.getTicker(), input.getOffset(), input.getSize());
}
```

**За контроллером.** Карточка котировки (`QuoteCard`) остаётся DTO для HTTP. В БД хранится подписка пользователя на тикер.

| Ответственность | Market Pulse | Вариант на Spring |
|---|---|---|
| Прочитать подписки | Репозиторий создаёт `PreparedStatement`, читает `ResultSet` и закрывает ресурсы. | Репозиторий передаёт SQL и параметры в `JdbcClient`, а тот выполняет запрос и закрывает ресурсы. |
| Представить строку таблицы объектом | JDBC-код выбирает нужные столбцы и читает их значения. | При выборе ORM подписку можно описать как JPA `@Entity`. Другой вариант - класс с `@Table` из Spring Data Relational для Spring Data JDBC. |
| Сохранить подписку и событие атомарно | Один `Connection`, явные `commit()` и `rollback()`. | `@Transactional` на методе Spring-бина задаёт границу транзакции для обеих записей. |
| Собрать зависимости | Guice, `MarketPulseModule` и методы `@Provides`. | Spring-контейнер, `@Configuration` и методы `@Bean`. |
| Прочитать настройки | `AppConfigLoader` разбирает properties через Apache Commons Configuration. | Spring Boot загружает свойства и связывает их с классом через `@ConfigurationProperties`. |

Начиная со Spring Framework 6, Spring MVC использует Servlet API из пространства имён `jakarta.servlet`. Для доступа к БД Spring JDBC по-прежнему использует `javax.sql.DataSource` из Java SE. [Spring и Jakarta EE](https://docs.spring.io/spring-framework/reference/overview.html), [JdbcClient](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jdbc/core/simple/JdbcClient.html), [Spring Data Relational](https://spring.io/projects/spring-data-relational/)
