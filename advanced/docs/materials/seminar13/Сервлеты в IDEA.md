# От формы до карточки котировки

```mermaid
sequenceDiagram
    participant UI as Страница /home
    participant F as Фильтры Tomcat
    participant W as SubscriptionServlet
    participant S as SubscriptionService
    UI->>F: POST /subscribe, ticker=T
    F->>W: Запрос с userId
    W->>S: subscribe(userId, ticker)
    S-->>W: Создана новая подписка или уже существовала
    W-->>F: Статус и JSON
    F-->>UI: 201 или 200
```

## POST /subscribe

```java
var input = new SubscriptionInput(request.getParameter("ticker"));
if (!json.valid(input, response)) {
    return;
}
String userId = (String) request.getAttribute(BasicAuthFilter.USER_ID);
boolean created = service.subscribe(userId, input.ticker());
json.write(response, created ? 201 : 200, Map.of("ticker", input.ticker(), "created", created));
```

| Ввод | HTTP | Что изменилось |
| --- | --- | --- |
| ` t ` | 201 | Создана подписка на T |
| `T` повторно | 200 | Одна подписка, `created: false` |
| Пустой тикер | 400 | Подписка не создана |

## GET /subscriptions?ticker=S&page=0&size=10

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

## Одна карточка: справочник и три цены

`SubscriptionService.card(String ticker) → CompletableFuture<QuoteCard>`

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

## Одна страница: запуск всех карточек и сбор в порядке тикеров

```java
var tickers = repository.find(userId, tickerPrefix, offset, limit);
var pending = tickers.stream().map(this::card).toList();
return pending.stream().map(CompletableFuture::join).toList();
```

| Что происходит с запросом | Где это видно |
| --- | --- |
| Контейнер вернул поток, ответ ещё можно дописать | `AsyncDemoServlet`: `startAsync()`, `start()`, `complete()` |
| Сокет готов к чтению или записи | `ReadListener.onDataAvailable`, `WriteListener.onWritePossible` и `isReady()` |
| Сетевые вызовы одной страницы имеют общий trace_id | `TraceFilter` и `TraceContext.capture` |
