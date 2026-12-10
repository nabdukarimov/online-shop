# API shartnomasi

Mobil ilova, admin bo'limi va bot uchun yagona manba. Backend shu shartnomaga mos yoziladi, mijozlar faqat shu yerdagi endpointlarni ishlatadi.

- **Bazaviy manzil:** lokal — `http://<host>:8080`, deploy — `https://<domen>` (8-bosqich, reverse-proxy orqali)
- **Format:** JSON, UTF-8. Sana-vaqt — ISO-8601 UTC (`2026-12-10T09:30:00Z`). Pul — butun son, so'mda.
- **Autentifikatsiya:** `Authorization: Bearer <JWT>`. Bot — `X-Bot-Token: <BOT_SERVICE_TOKEN>`.

| Kirish | Kim |
|---|---|
| 🌐 `PUBLIC` | hamma |
| 👤 `CUSTOMER` | tizimga kirgan xaridor (admin ham shu endpointlarni ishlata oladi) |
| 🛠 `ADMIN` | faqat admin |
| 🤖 `BOT` | faqat bot (`X-Bot-Token`) |

## 0. Umumiy

### Xato formati

```json
{
  "code": "INSUFFICIENT_STOCK",
  "message": "Omborda yetarli mahsulot yo'q",
  "details": [{ "productId": 7, "requested": 3, "available": 1 }]
}
```

| HTTP | `code` | Qachon |
|---|---|---|
| 400 | `VALIDATION_ERROR` | maydon xato; `details: [{field, message}]` |
| 400 | `CART_EMPTY` | bo'sh savat bilan buyurtma |
| 401 | `UNAUTHORIZED` | token yo'q yoki muddati o'tgan |
| 401 | `INVALID_CREDENTIALS` | telefon yoki parol noto'g'ri |
| 403 | `FORBIDDEN` | roli yetmaydi |
| 404 | `NOT_FOUND` | topilmadi (boshqa xaridorning buyurtmasi ham) |
| 409 | `PHONE_TAKEN` | telefon band |
| 409 | `INSUFFICIENT_STOCK` | qoldiq yetmaydi; `details` bilan |
| 409 | `PRODUCT_UNAVAILABLE` | savatdagi mahsulot o'chirilgan (`active = false`); `details: [{productId}]` |
| 409 | `INVALID_STATUS_TRANSITION` | ruxsat etilmagan holat o'tishi |
| 409 | `CATEGORY_NOT_EMPTY` | mahsuloti bor kategoriyani o'chirish |
| 409 | `CATEGORY_NAME_TAKEN` | kategoriya nomi band (yaratish va tahrirlash) |
| 409 | `PRODUCT_MODIFIED` | admin mahsulotni eski `version` bilan tahrirlamoqchi (oraliqda buyurtma yoki boshqa tahrir uni o'zgartirgan) — yangilab, qayta yuborish kerak |
| 423 | `ACCOUNT_LOCKED` | ko'p noto'g'ri parol; `details: {retryAfterSeconds}` |
| 429 | `TOO_MANY_REQUESTS` | Login: IP bo'yicha limit · Bot Telegram bog'lash: chat bo'yicha 5 noto'g'ri kod → 15 daqiqa; `Retry-After` sarlavhasi bilan |
| 405 | `METHOD_NOT_ALLOWED` | yo'l bor, metod noto'g'ri |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | tana JSON (yoki rasm uchun multipart) emas |
| 500 | `INTERNAL_ERROR` | kutilmagan xato; tafsilot javobga chiqmaydi, faqat log'ga |

### Sahifalash

So'rov: `?page=0&size=20` (`page` ≥ 0, `size` 1–50; chegaradan tashqari → `400 VALIDATION_ERROR`). Javob:

```json
{ "items": [ ... ], "page": 0, "size": 20, "totalItems": 134, "totalPages": 7 }
```

### Validatsiya qoidalari

| Maydon | Qoida |
|---|---|
| `phone` | `^\+998\d{9}$` |
| `password` | 8–64 belgi |
| `fullName`, `customerName` | 2–100 belgi, bo'sh emas |
| `address` | 5–255 belgi, bo'sh emas |
| `price` | ≥ 0 |
| `stock` | ≥ 0 |
| `quantity` | ≥ 1 |

---

## 1. Auth

### `POST /api/auth/register` 🌐
```json
{ "fullName": "Ali Valiyev", "phone": "+998901234567", "password": "maxfiy123" }
```
`201` → `AuthResponse` · `400 VALIDATION_ERROR` · `409 PHONE_TAKEN`

### `POST /api/auth/login` 🌐
```json
{ "phone": "+998901234567", "password": "maxfiy123" }
```
`200` → `AuthResponse` · `401 INVALID_CREDENTIALS` · `423 ACCOUNT_LOCKED` · `429 TOO_MANY_REQUESTS`

```json
// AuthResponse
{
  "token": "eyJhbGciOi...",
  "expiresAt": "2026-12-11T09:30:00Z",
  "user": { "id": 1, "fullName": "Ali Valiyev", "phone": "+998901234567", "role": "CUSTOMER", "telegramLinked": false }
}
```

**Blok qoidasi:** ketma-ket 5 ta noto'g'ri parol → akkaunt 15 daqiqaga bloklanadi. Muvaffaqiyatli kirish hisoblagichni nolga qaytaradi.

### `GET /api/me` 👤
`200` → `user` obyekti (yuqoridagi kabi).

### `POST /api/me/telegram-link` 👤
Telegram'ni akkauntga bog'lash uchun bir martalik kod (10 daqiqa amal qiladi).
```json
{ "code": "K7P2QX", "deepLink": "https://t.me/<bot_username>?start=K7P2QX", "expiresAt": "2026-12-10T09:40:00Z" }
```
Ilova `deepLink` ni ochadi → Telegram'da «Start» → bot kodni backend'ga yuboradi (6-bo'lim). Javob `200`. Kod bir martalik: ishlatilgach o'chiriladi. Yangi kod so'ralsa, eskisi (va muddati o'tganlar) bekor bo'ladi. Kod katta-kichik harfga qaramaydi. `TELEGRAM_BOT_USERNAME` berilmagan bo'lsa `deepLink: null`.

---

## 2. Katalog 🌐

### `GET /api/categories`
```json
[ { "id": 1, "name": "Telefonlar", "productCount": 12 } ]
```
`productCount` — faqat katalogda ko'rinadigan (`active`) mahsulotlar soni.

### `GET /api/products?categoryId=1&q=iphone&page=0&size=20`
- `q` — nom bo'yicha qidiruv (katta-kichik harf farqsiz, qism so'z ham). Ilova yozish davomida ~300 ms debounce bilan chaqiradi (US-4.2).
- Faqat `active` mahsulotlar.
- Tartib: avval mavjudlari, keyin nom bo'yicha.

`200` → sahifa, `items`:
```json
{
  "id": 7, "categoryId": 1, "name": "iPhone 15", "price": 12500000,
  "imageUrl": "/images/7-a1b2c3.jpg", "stock": 0, "available": false
}
```
`available: false` → ilovada «Mavjud emas» (US-4.1). `imageUrl` rasm yuklanmaguncha `null` — ilova o'rniga placeholder rasm ko'rsatadi.

### `GET /api/products/{id}`
`200` → yuqoridagi obyekt · `404`

### `GET /images/{fileName}`
Rasm fayli (`image/jpeg`, `image/png`, `image/webp`).

---

## 3. Savat 👤

Savat serverda saqlanadi (`cart_items`), qurilma almashsa ham yo'qolmaydi.

### `GET /api/cart`
```json
{
  "items": [
    { "productId": 7, "name": "iPhone 15", "imageUrl": "/images/7-a1b2c3.jpg",
      "price": 12500000, "quantity": 2, "stock": 5, "available": true, "lineTotal": 25000000 }
  ],
  "totalAmount": 25000000
}
```

Savat qatoridagi `available` — shu qator **hozir buyurtmadan o'tadimi**: mahsulot `active` va `stock >= quantity` (katalogdagi `available` esa `stock > 0`). O'chirilgan mahsulot savatda qoladi, `available: false` bilan. `totalAmount` — hamma qatorlar yig'indisi.

### `PUT /api/cart/items/{productId}`
Mahsulotni qo'shish yoki miqdorni **o'rnatish** (+/− tugmalari yangi miqdorni yuboradi).
```json
{ "quantity": 3 }
```
`200` → yangilangan `Cart` · `404` (mahsulot yo'q yoki `active` emas) · `409 INSUFFICIENT_STOCK` (miqdor qoldiqdan katta)

### `DELETE /api/cart/items/{productId}`
`200` → yangilangan `Cart`

---

## 4. Buyurtmalar 👤

### `POST /api/orders`
Savatdagi hamma mahsulotdan buyurtma yaratadi. To'lov har doim yetkazishda.
```json
{ "customerName": "Ali Valiyev", "phone": "+998901234567", "address": "Toshkent, Chilonzor 9-kvartal, 12-uy" }
```
Bitta tranzaksiyada: qoldiq atomik kamayadi → buyurtma saqlanadi → savat tozalanadi → `NEW_ORDER` hodisasi yoziladi.

`201` → `Order` · `400 VALIDATION_ERROR` · `400 CART_EMPTY` · `409 INSUFFICIENT_STOCK` / `409 PRODUCT_UNAVAILABLE` (hech narsa o'zgarmaydi, savat saqlanadi)

```json
// Order
{
  "id": 1024,
  "status": "NEW",
  "customerName": "Ali Valiyev",
  "phone": "+998901234567",
  "address": "Toshkent, Chilonzor 9-kvartal, 12-uy",
  "paymentMethod": "CASH_ON_DELIVERY",
  "items": [ { "productId": 7, "productName": "iPhone 15", "unitPrice": 12500000, "quantity": 2, "lineTotal": 25000000 } ],
  "totalAmount": 25000000,
  "createdAt": "2026-12-10T09:30:00Z",
  "updatedAt": "2026-12-10T09:30:00Z"
}
```

### `GET /api/orders/my?page=0&size=20`
O'z buyurtmalari, `createdAt` bo'yicha yangisi birinchi (US-4.5). `items` — `Order` (mahsulotlar ro'yxatisiz, `itemCount` bilan — miqdorlar yig'indisi).

### `GET /api/orders/my/{id}`
`200` → `Order` · `404` — yo'q **yoki boshqa xaridorniki** (IDOR'dan himoya: borligini ham oshkor qilmaydi).

Ilova holatni yangilash uchun (US-4.5) tarix va buyurtma ekrani ochiq turganda har 30 soniyada, shuningdek ekran ochilganda va pull-to-refresh'da qayta so'raydi.

---

## 5. Admin 🛠

Admin bo'limi — Flutter ilova ichida, `role = ADMIN` bilan kirilganda ochiladi.

### Kategoriyalar
Katalog kategoriyalar bo'yicha ko'rsatiladi (US-4.1), shuning uchun admin ularni yarata olishi kerak.

| Metod | Yo'l | Body | Javob |
|---|---|---|---|
| `POST` | `/api/admin/categories` | `{ "name": "Telefonlar" }` | `201` · `409 CATEGORY_NAME_TAKEN` |
| `PUT` | `/api/admin/categories/{id}` | `{ "name": "..." }` | `200` · `404` · `409 CATEGORY_NAME_TAKEN` |
| `DELETE` | `/api/admin/categories/{id}` | — | `204` · `409 CATEGORY_NOT_EMPTY` (kategoriyada birorta mahsulot bo'lsa, o'chirilgani ham hisoblanadi — shuning uchun `productCount: 0` bo'lsa ham o'chmasligi mumkin; nomini o'zgartirish mumkin) |

### Mahsulotlar
| Metod | Yo'l | Body | Javob |
|---|---|---|---|
| `GET` | `/api/admin/products?categoryId=&includeInactive=false&page=` | — | sahifa |
| `POST` | `/api/admin/products` | `ProductRequest` | `201` |
| `PUT` | `/api/admin/products/{id}` | `ProductRequest` | `200` · `404` |
| `DELETE` | `/api/admin/products/{id}` | — | `204` (`active = false`) · `404` |
| `POST` | `/api/admin/products/{id}/image` | `multipart/form-data`, maydon `file` (jpg/png/webp, ≤ 5 MB; tur fayl ichidan aniqlanadi) | `200` → `{ "imageUrl": "..." }` · `400 VALIDATION_ERROR` (`field: file`) · `404` |

```json
// ProductRequest
{ "categoryId": 1, "name": "iPhone 15", "price": 12500000, "stock": 5, "active": true, "version": 3 }
```
`price < 0` yoki `stock < 0` → `400 VALIDATION_ERROR` (US-4.9). Mavjud bo'lmagan `categoryId` → `400 VALIDATION_ERROR` (`field: categoryId`).

Admin endpointlari mahsulotni katalogdagi obyekt ko'rinishida qaytaradi, qo'shimcha `active` (`includeInactive=true` da o'chirilganlarni ajratish va qayta yoqish uchun) va `version` maydonlari bilan.

**`version`** — optimistik qulf. `POST` da kerak emas; `PUT` da majburiy (yo'q → `400 VALIDATION_ERROR`, `field: version`), admin oxirgi o'qigan qiymatni yuboradi. Buyurtma va bekor qilish ham `version` ni oshiradi, shuning uchun admin eskirgan qoldiq bilan buyurtma kamaytirgan qiymatni ustidan yoza olmaydi → `409 PRODUCT_MODIFIED`.

### Buyurtmalar (CRM)
| Metod | Yo'l | Izoh |
|---|---|---|
| `GET` | `/api/admin/orders?status=NEW&page=` | Hamma buyurtmalar, yangisi birinchi; `status` bo'yicha filtr |
| `GET` | `/api/admin/orders/{id}` | `Order` + `customer: {id, fullName, phone}` (xaridorning o'z javobida `customer` yo'q) |
| `PATCH` | `/api/admin/orders/{id}/status` | `{ "status": "CONFIRMED" }` |

`PATCH` javoblari: `200` → `Order` + `customer` · `409 INVALID_STATUS_TRANSITION` (`details: {from, to, allowed: [...]}`).
O'tish atomik (`UPDATE ... WHERE status = :from`), shuning uchun parallel so'rovlardan faqat bittasi o'tadi. `CANCELLED` ga o'tganda qoldiq shu tranzaksiyada qaytariladi. `ORDER_STATUS_CHANGED` hodisasi faqat xaridor Telegram'ni bog'lagan bo'lsa yoziladi.

---

## 6. Bot 🤖 (`X-Bot-Token`)

Bot bazaga ulanmaydi — faqat shu endpointlar.

### `GET /api/bot/events?limit=50`
`limit` 1–100 (standart 50), chegaradan tashqari → `400`.
Yetkazilmagan hodisalar, `id` bo'yicha o'sish tartibida. Bot har ~2 soniyada so'raydi.

```json
[
  {
    "id": 501, "type": "NEW_ORDER", "createdAt": "2026-12-10T09:30:00Z",
    "payload": {
      "orderId": 1024, "customerName": "Ali Valiyev", "phone": "+998901234567",
      "address": "Toshkent, Chilonzor 9-kvartal, 12-uy", "totalAmount": 25000000,
      "items": [ { "name": "iPhone 15", "quantity": 2, "unitPrice": 12500000 } ]
    }
  },
  {
    "id": 502, "type": "ORDER_STATUS_CHANGED", "createdAt": "2026-12-10T10:05:00Z",
    "payload": { "orderId": 1024, "status": "CONFIRMED", "telegramChatId": 123456789 }
  }
]
```

| `type` | Kimga | Xabar |
|---|---|---|
| `NEW_ORDER` | admin (`ADMIN_CHAT_ID`, bot `.env` da) | raqam, mahsulotlar, summa, ism, telefon, manzil (US-4.7) |
| `ORDER_STATUS_CHANGED` | `telegramChatId` | raqam va yangi holat (US-4.6) |

### `POST /api/bot/events/{id}/ack`
Hodisa yuborildi → `delivered_at` qo'yiladi. `204` · `404`. Takroriy ack ham `204` (birinchi `delivered_at` saqlanadi).
Telegram'ga yuborish xato bo'lsa, bot ack qilmaydi va keyingi so'rovda qayta urinadi. Yetkazish «kamida bir marta»: bot yuborib, ack'dan oldin o'chib qolsa, xabar takrorlanadi.

### `POST /api/bot/telegram-link`
```json
{ "code": "K7P2QX", "chatId": 123456789 }
```
`200` → `{ "fullName": "Ali Valiyev" }` (bot «Akkaunt bog'landi» deydi) · `404` kod yo'q yoki muddati o'tgan · `429 TOO_MANY_REQUESTS` (+ `Retry-After`) — shu chatdan 5 ta noto'g'ri kod, chat 15 daqiqa bloklanadi; blok paytida to'g'ri kod ham qabul qilinmaydi, muvaffaqiyatli bog'lashdan keyin hisob nollanadi.
Bitta chat ↔ bitta akkaunt: chat boshqa akkauntga bog'lansa, eski bog'lanish olib tashlanadi va avvalgi akkaunt xabar olmay qoladi (US-4.6 — xabar faqat bog'langan akkauntga keladi).

Ruxsatsiz yoki noto'g'ri `X-Bot-Token` → `401`.

---

## 7. Texnik

### `GET /actuator/health` 🌐
`200 {"status":"UP"}` — Docker healthcheck uchun.

## Muhit o'zgaruvchilari (4-bosqichda `.env.example` ga)

| O'zgaruvchi | Kim ishlatadi |
|---|---|
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | db (compose'da backend'ga `DB_*` sifatida uzatiladi) |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | backend (`DB_URL` standart: `jdbc:postgresql://localhost:5432/shop`) |
| `JWT_SECRET` | backend (kamida 32 bayt; bo'lmasa backend ishga tushmaydi) |
| `UPLOAD_DIR` | backend — mahsulot rasmlari papkasi (standart `./uploads`) |
| `BOT_SERVICE_TOKEN` | backend, bot (kamida 32 belgi; qisqa bo'lsa backend ishga tushmaydi) |
| `ADMIN_PHONE`, `ADMIN_PASSWORD` | backend (birinchi ishga tushganda admin yaratish) |
| `TELEGRAM_BOT_TOKEN`, `TELEGRAM_BOT_USERNAME`, `ADMIN_CHAT_ID` | bot (`TELEGRAM_BOT_USERNAME` — backend ham, `deepLink` uchun) |
| `BACKEND_URL` | bot |
