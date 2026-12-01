<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" session="false" %>
<!doctype html>
<html lang="ru">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Избранные бумаги | Market Pulse</title>
  <style>
    :root { color-scheme: light; font-family: "Inter", system-ui, sans-serif; color: #172f32; background: #f5f7f5; }
    * { box-sizing: border-box; }
    body { margin: 0; }
    header { background: #153839; color: #fff; padding: 1.1rem max(5vw, calc((100vw - 64rem) / 2)); font-weight: 700; }
    main { width: min(90%, 64rem); margin: 3rem auto; }
    h1 { font-size: clamp(2rem, 5vw, 3.2rem); margin-bottom: 1.5rem; }
    h2 { font-size: 1.25rem; margin: 0 0 1rem; }
    section { border: 1px solid #d5dfda; border-radius: .65rem; background: white; padding: 1.4rem; margin: 1rem 0; }
    form { display: flex; flex-wrap: wrap; gap: .8rem; align-items: flex-end; }
    label { display: grid; gap: .3rem; font-size: .88rem; font-weight: 600; }
    input, button { font: inherit; border-radius: .3rem; padding: .55rem .75rem; min-height: 2.6rem; }
    input { border: 1px solid #9aaca7; max-width: 100%; }
    input[type=number] { width: 7rem; }
    button { border: 1px solid #205f57; background: #205f57; color: white; font-weight: 600; cursor: pointer; }
    button:disabled { opacity: .6; }
    .scroll { overflow-x: auto; }
    table { border-collapse: collapse; width: 100%; }
    th, td { padding: .7rem .55rem; text-align: left; border-bottom: 1px solid #dae1de; white-space: nowrap; }
    th { font-size: .85rem; }
    [role=status] { color: #405751; }
    [role=status]:empty { margin: 0; }
  </style>
</head>
<body>
<header>Market Pulse</header>
<main>
  <h1>Избранные бумаги</h1>
  <section>
    <h2>Добавить подписку</h2>
    <form id="subscribe" action="subscribe" method="post">
      <label>Тикер<input name="ticker" required maxlength="16" placeholder="Например, SBER"></label>
      <button>Подписаться</button>
    </form>
    <p id="save-status" role="status"></p>
  </section>
  <section>
    <h2>Мои подписки</h2>
    <form id="query" action="subscriptions" method="get">
      <label>Начало тикера<input name="ticker" maxlength="16" placeholder="Все бумаги"></label>
      <label>Страница с 0<input name="page" type="number" min="0" value="0" required></label>
      <label>На странице<input name="size" type="number" min="1" max="100" value="10" required></label>
      <button>Показать</button>
    </form>
    <p id="list-status" role="status"></p>
    <div class="scroll">
      <table id="cards" hidden>
        <thead><tr>
          <th>Тикер</th><th>Название</th><th>Мин.</th><th>Макс.</th><th>Медиана</th>
          <th>Последняя</th><th>Время (UTC)</th><th>Источников</th>
        </tr></thead>
        <tbody></tbody>
      </table>
    </div>
  </section>
</main>
<script>
  const subscribe = document.querySelector('#subscribe');
  const query = document.querySelector('#query');
  const table = document.querySelector('#cards');
  const saveStatus = document.querySelector('#save-status');
  const listStatus = document.querySelector('#list-status');
  let latestQuery = 0;

  async function fetchJson(url, options) {
    const response = await fetch(url, options);
    if (!response.ok) {
      const problem = await response.json().catch(() => ({}));
      throw new Error('HTTP ' + response.status + '. ' + (problem.error || response.statusText));
    }
    return {status: response.status, body: await response.json()};
  }

  function showCards(cards) {
    const body = table.tBodies[0];
    body.replaceChildren();
    for (const card of cards) {
      const row = body.insertRow();
      const p = card.prices;
      const fields = [card.ticker, card.name, p?.min, p?.max, p?.median,
        p?.latest?.amount, p?.latest?.timestamp, p?.sourceCount ?? 0];
      for (const value of fields) row.insertCell().textContent = value ?? '—';
    }
    table.hidden = cards.length === 0;
  }

  async function loadCards() {
    const currentQuery = ++latestQuery;
    const url = new URL(query.action);
    url.search = new URLSearchParams(new FormData(query)).toString();
    table.hidden = true;
    listStatus.textContent = 'Загружаем подписки…';
    try {
      const result = await fetchJson(url);
      if (currentQuery !== latestQuery) return;
      showCards(result.body);
      listStatus.textContent = result.body.length ? '' : 'На этой странице пока нет подписок.';
    } catch (error) {
      if (currentQuery === latestQuery) listStatus.textContent = error.message;
    }
  }

  subscribe.addEventListener('submit', async event => {
    event.preventDefault();
    const button = subscribe.querySelector('button');
    button.disabled = true;
    try {
      const result = await fetchJson(subscribe.action, {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({ticker: new FormData(subscribe).get('ticker')})
      });
      saveStatus.textContent = result.status === 201
        ? 'Добавлена подписка на ' + result.body.ticker
        : 'Подписка на ' + result.body.ticker + ' уже есть.';
      subscribe.reset();
      await loadCards();
    } catch (error) {
      saveStatus.textContent = error.message;
    } finally {
      button.disabled = false;
    }
  });
  query.addEventListener('submit', event => { event.preventDefault(); loadCards(); });
  loadCards();
</script>
</body>
</html>
