# Подписки и котировки в IDEA

Откройте `advanced/requests.http` и `/home` в браузере. В учебной конфигурации логин `sergey`, пароль `seminar13`. До лайвкодинга JSP открывается, а вместо списка показывает HTTP 501 и имя метода, который предстоит написать. Поставьте точки останова в `HomeServlet.doGet` и `BasicAuthFilter.doFilter`. Проследите, где появляется атрибут запроса `userId` и кто передаёт управление JSP.

## Записать подписку

В `SubscriptionServlet.doPost` оставьте проверку пути и замените ответ 501. Форма и HTTP-клиент IDEA посылают `application/x-www-form-urlencoded`. Идентификатор пользователя уже проверил фильтр. Тикер и данные запроса должны оставаться локальными переменными метода, поскольку один экземпляр сервлета обслуживает несколько потоков.

```java
var input = new SubscriptionInput(request.getParameter("ticker"));
if (!json.valid(input, response)) {
    return;
}
String userId = (String) request.getAttribute(BasicAuthFilter.USER_ID);
boolean created = service.subscribe(userId, input.ticker());
json.write(response, created ? 201 : 200, Map.of("ticker", input.ticker(), "created", created));
```

Первая отправка ` t ` даёт 201 и тикер `T`. Повтор даёт 200 и `created: false`. Пустой тикер или `T!` дают 400. В `SubscriptionInput` видны нормализация и правила Jakarta Validation. JSON ошибки и статус записывает `json.valid`, поэтому после него нужен ранний выход. Отправьте форму на JSP и найдите ту же подписку в отладчике в репозитории в памяти.

## Прочитать страницу

В `SubscriptionServlet.doGet` сохраните проверку пути. Разберите параметры и вызовите валидатор до обращения к репозиторию. У запроса без параметров префикс пустой, номер страницы 0, размер 10. Диапазон размера от 1 до 100. Умножение номера на размер должно помещаться в `int`.

```java
PageInput page;
try {
    page = PageInput.from(request.getParameter("ticker"),
            request.getParameter("page"), request.getParameter("size"));
} catch (NumberFormatException e) {
    json.error(response, 400, "Параметры page и size должны быть целыми числами");
    return;
}
if (!json.valid(page, response)) {
    return;
}
String userId = (String) request.getAttribute(BasicAuthFilter.USER_ID);
json.write(response, 200, service.cards(userId, page.ticker(), page.offset(), page.size()));
```

В `SubscriptionService.cards` начните с `repository.find(userId, tickerPrefix, offset, limit)`. На этом шаге попросите группу вернуть для каждого тикера `QuoteCard.of(ticker, Optional.empty(), List.of())`. Посмотрите порядок двух страниц в IDEA. Отсутствие подходящих строк даёт 200 и `[]`. Порядок задаёт репозиторий. Пока сторонние системы не участвуют.

## Добавить название и цены

На одну бумагу нужны четыре независимых задания. В `SubscriptionService` выделите метод, который принимает тикер и возвращает `CompletableFuture<QuoteCard>`. Сначала передайте исполнителю запрос названия и по одному запросу для каждого `PriceSource`. Контекст логирования снимайте в вызывающем потоке.

```java
var name = CompletableFuture.supplyAsync(
        TraceContext.capture(() -> quotes.name(ticker)), executor);
var prices = Arrays.stream(PriceSource.values())
        .map(source -> CompletableFuture.supplyAsync(
                TraceContext.capture(() -> quotes.price(ticker, source)), executor))
        .toList();

return CompletableFuture.allOf(prices.toArray(CompletableFuture[]::new))
        .thenCombine(name, (done, company) -> {
            var available = prices.stream()
                    .map(CompletableFuture::join)
                    .flatMap(Optional::stream)
                    .toList();
            return QuoteCard.of(ticker, company, available);
        });
```

Назовите метод `card`. В `cards` запустите задачи для всех тикеров выбранной страницы, соберите их в список и только затем ожидайте. Если объединить оба прохода в одну ленивую цепочку, вызов `join` для первой бумаги задержит отправку второй.

```java
var tickers = repository.find(userId, tickerPrefix, offset, limit);
var pending = tickers.stream().map(this::card).toList();
return pending.stream().map(CompletableFuture::join).toList();
```

`QuoteGateway` возвращает `Optional.empty()` при недоступности поставщика. Остальные результаты остаются в карточке. Прерывание потока должно отменять работу. В `QuoteCard.of` откройте расчёт медианы и сравнение времени, которое указал поставщик. У `T` цена 314 приходит раньше цены 310, хотя timestamp у 314 более свежий. Для двух успешных цен медиана равна 312. У `SBER` нет названия и есть одна цена. У `UNKNOWN` остаётся тикер, а `name` и `prices` равны `null`.

Отправьте четыре POST из файла запросов. Очистите журнал учебного WireMock, загрузите страницу с префиксом `T` и прочитайте журнал вновь. Ожидаются один `/instruments/T` и три `/prices/.../T`. Для пустой страницы журнал должен остаться пустым. В браузере выполните тот же поиск. Форма отправляет те же параметры, таблица отображает ответ API.

## Где поток ждёт

В рабочем GET поток Tomcat ждёт `join` в `cards`, пока исполнитель делает HTTP-вызовы. Сравните с готовым `GET /demo/async`. Проследите `startAsync()`, возврат из `doGet`, выполнение задачи и `complete()`. В JSON видны имена потоков. Поставьте брейкпоинт в задаче с параметром **Suspend: Thread**, чтобы проследить возврат первого потока. В `AccessLogFilter` значение `dispatchMs` измеряет время обхода цепочки фильтров. Для асинхронного запроса завершение ответа может произойти позже.

В IDEA откройте объявления `ServletInputStream.setReadListener` и `ServletOutputStream.setWriteListener`. У `ReadListener.onDataAvailable` чтение продолжается, пока `isReady()` и данные ещё есть. У `WriteListener.onWritePossible` запись продолжается, пока выходной поток готов. Эти обратные вызовы позволяют обрабатывать большие тела без ожидания готовности сокета. Для демонстрации короткого JSON достаточно `AsyncContext`.

## Проверить фильтры

Отправьте GET без заголовка Authorization. Проверьте 401, заголовок `WWW-Authenticate`, `X-Trace-Id` и запись об отказе в журнале. Повторите с авторизацией и `X-Trace-Id: seminar13-page-t`, затем без trace-заголовка. В последнем случае UUID создаёт `TraceFilter`. Найдите то же значение в MDC рабочего потока и посмотрите, как `TraceContext` восстанавливает прежнее состояние после завершения задачи.

Перезапустите приложение с хранилищем в памяти и снова откройте список. Данные исчезли. Повторите сценарий с JDBC после реализации репозитория и сравните результат второго запуска.
