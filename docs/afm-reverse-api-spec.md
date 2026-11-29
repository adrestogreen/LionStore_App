# Специфікація Reverse API сайту afm.com.ua

> **Походження документа:** дослідження замовника (reverse engineering мережевих взаємодій особистого кабінету). Додається до ТЗ LionStore як довідковий матеріал для імплементації `AfmAdapter` на Ktor-сервері (розділ 6.10 ТЗ).
>
> **Безпека:** логін/пароль навмисно замінені на плейсхолдери. Справжні креденшели зберігаються тільки в зашифрованому конфігураційному файлі сервера і не мають потрапляти в репозиторій.
>
> **Увага:** приватні ендпоінти можуть змінитися без попередження. Перед імплементацією — smoke-тест усіх ендпоінтів; у раніме після — деградація до останнього кешованого прайса (див. ТЗ 6.10).

---

## 1. Загальна архітектура

Сайт `afm.com.ua` використовує гібридну архітектуру: публічна частина рендериться на сервері з асинхронними JSON-ендпоінтами (пошук, автокомпліт, меню), а клієнтський кабінет (`/customer/*`) оперує REST-подібним API з обміном даними у форматі **JSON**.

```
Мобільний/серверний клієнт (AfmAdapter)
    │  HTTP + Cookie Auth (cstauth)
    ▼
afm.com.ua:  /do-login · /price-files/*.yml · /search · /customer/basket/*
             /customer/orders/* · /customer/defective-goods/* · /notifications
```

## 2. Автентифікація

1. Токен доступу — кукі `cstauth` (Customer Authentication Token), видається після входу.
2. Додаткова кукі `uidtrack2` (аналітика сайту).
3. Кукі живе тривалий час; на сервері зберігається в зашифрованому конфізі.
4. Валідація сесії — запитом до `/notifications` або `/customer/basket`. При `401` / редіректі на `/login` — прозорий re-login.

## 3. Каталог ендпоінтів

### 3.1 Автентифікація

#### `POST /do-login`

Headers: `Content-Type: application/json`, `Accept: application/json, text/plain, */*`, звичайні браузерні `User-Agent`, `Origin: https://afm.com.ua`, `Referer: https://afm.com.ua/login`.

```json
{
  "login": "<логін>",
  "password": "<пароль>",
  "lang": "uk-ua",
  "w": 1080
}
```

Успіх:

```json
{ "status": "success", "location": "/" }
```

`Set-Cookie: cstauth=...; path=/; domain=afm.com.ua`

Помилка:

```json
{ "status": "error", "message": "Неправильний логін або пароль" }
```

#### `POST /do-password-restore`

```json
{ "login": "<логін>", "email": "user@example.com", "lang": "uk-ua" }
```

### 3.2 Каталог, пошук, база товарів

#### `GET /price-files/afm.com.ua-instock.yml` та `/price-files/afm.com.ua-all.yml`

Найефективніший спосіб отримати всю номенклатуру без навантаження на сервер: стандартний YML/XML-каталог (Yandex Market / Rozetka / Prom), ~4.3 МБ у стиснутому вигляді. Оновлюється раз на кілька годин — перевіряти `Last-Modified` / `ETag`.

```xml
<offer available="true" id="89814266">
    <price>367.28</price>
    <currencyId>UAH</currencyId>
    <categoryId>00001024</categoryId>
    <name><![CDATA[Дисплей Tecno Spark GO 1 (KL4)/ Spark Go 1S/ Spark 30C/ Pop 9 4G чорний]]></name>
</offer>
```

#### `GET /catalog/menu/{code}`

Підкатегорії каталогу в JSON. `{code}` — код батьківської категорії (наприклад `00000986` — запчастини до мобільних телефонів, `00001024` — дисплеї).

```json
[
  {
    "id": 721318,
    "code": "00001024",
    "title": "Дисплеї",
    "url": "/catalog/c00000986-.../c00001024-displeyi",
    "container": true,
    "type": ""
  }
]
```

#### `GET /search/suggest?query={query}&code-only={bool}`

Живий пошук (автокомпліт), мінімум 3 символи.

```json
[
  { "code": "00000986", "title": "Запчастини до мобільних телефонів", "hits": 142 },
  { "code": "89814266",  "title": "Дисплей Tecno Spark GO 1",         "hits": 1 }
]
```

#### `GET /search?query={query}&xhr=true&page={page}&scope={scope}`

Пошук з JSON-пагінацією (`xhr=true` — JSON замість HTML). Відповідь:

```json
{
  "page": 2,
  "have_more": true,
  "products": "<div class=\"catalog__card\" ...>...</div>"
}
```

HTML-фрагмент карток містить `itemprop="sku"`, `itemprop="price"`, `itemprop="name"`, `data-code`.

### 3.3 Кошик і замовлення

#### `POST /customer/basket/add`

Cookie: `cstauth`.

```json
{ "code": "89814266", "quantity": 2 }
```

```json
{ "status": "success", "message": "Товар додано у кошик",
  "data": { "action": "basket", "quantity": 5 } }
```

#### `POST /customer/basket/save` — пакетне оновлення кількостей

```json
[ { "code": "89814266", "quantity": 3 }, { "code": "89802841", "quantity": 1 } ]
```

#### `POST /customer/basket/delete` — видалення позицій

```json
["89814266", "89802841"]
```

#### `POST /customer/basket/order` — підтвердження замовлення

```json
{
  "comment": "Відправити сьогодні Новою Поштою на склад №3",
  "products": [
    { "code": "89814266", "quantity": 3 },
    { "code": "89802841", "quantity": 1 }
  ]
}
```

#### `POST /customer/basket/instant-order` — миттєве замовлення з картки товару

```json
{ "comment": "Терміново, клієнт чекає",
  "products": [ { "code": "89814266", "quantity": 1 } ] }
```

### 3.4 Синхронізація замовлень

#### `GET /customer/orders`

Список замовлень: посилання `/customer/orders/{order_hash}`, дата (`28.09.2026 15:59:18`), сума.

#### `GET /customer/orders/{order_hash}`

Повний перелік позицій — таблиця `#order-content`: код (SKU AFM), найменування, кількість, ціна (USD/UAH), сума.

**Логіка для LionStore:** замовлення автоматично імпортується у статус «Очікується доставка»; при прийомі позиції позначаються прийнятими і стають «у наявності» (ТЗ 6.6).

### 3.5 Модуль браку (`/customer/defective-goods/*`) — ПОКИ НЕ ВИКОРИСТОВУЄТЬСЯ

За рішенням ТЗ (6.7) акт повернення — внутрішній документ; ці ендпоінти — резерв на майбутнє:

- `GET /customer/defective-goods/latest` — позиції за 3 місяці, доступні для повернення (`data-code`, `data-quantity`, `.js-title`, `.js-price` USD, `.js-sum`).
- `POST /customer/defective-goods/save` — створення акту:

```json
{
  "comment": "Повернення браку за вересень 2026",
  "products": [
    { "code": "89814266", "quantity": 1, "comment": "Не працює сенсор у нижній частині" }
  ]
}
```

- `GET /customer/defective-goods/{id}/show` — JSON акту (`total_sum`, products з code/title/quantity/price/sum/date/comment).
- `POST /customer/defective-goods/notification` — передача ТТН Нової Пошти: `{ "target_id": 104637, "delivery": "59001791694340", "invoice": "Акт повернення №104637" }`.
- `GET /customer/defective-goods/{id}/download` — друкований акт для вкладення в посилку.

### 3.6 Статус, курс, баланс

#### `GET /notifications?w={screen_width}`

```json
{ "online": 42, "msgcount": 0, "product_count": 0 }
```

Курс долара (наприклад `45.40 грн/$`), баланс/заборгованість (наприклад `-2694.89 $`), кількість позицій у кошику — з хедера кабінету (парсинг HTML-хедера сесії).

## 4. Рекомендації з безпеки та експлуатації

1. **Креденшели** — тільки в зашифрованому конфізі сервера; не в коді, не в репозиторії (логін/пароль у цьому документі замінені плейсхолдерами).
2. **Прайс** — завантажувати не частіше ніж раз на годину (відповідно до ТЗ 6.5), з перевіркою `Last-Modified` / `ETag`.
3. **User-Agent** — стандартний мобільного браузера, щоб не тригерити WAF/DDoS-захист.
4. **Rate-limit** — між серією запитів дотримуватися пауз; не паралелити агресивно.
5. **Smoke-тест** перед кожним релізом сервера: login → price-files (HEAD/ETag) → notifications → orders list.
6. **Деградація** — при збої AFM додаток працює на останньому кешованому прайсі; у журналі сервера — помилка інтеграції + повідомлення адміну.
