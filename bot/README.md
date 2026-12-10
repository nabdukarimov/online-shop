# bot

Telegram bot: yangi buyurtmada adminga, holat o'zgarganda xaridorga xabar yuboradi.

- **Stack:** Java 21, Spring Boot 3.5, Telegram Bot API (`RestClient`, long polling)
- **Qoida:** bazaga ulanmaydi — faqat backend API (`/api/bot/**`, `X-Bot-Token`)
- **Shartnoma:** [`docs/api.md`](../docs/api.md), 6-bo'lim
- **Mas'ul agent:** `bot-dev` · Bosqich: 5

## Qanday ishlaydi

- **Hodisalar:** har ~2 s `GET /api/bot/events?limit=50` (`X-Bot-Token`), id tartibida. Telegram'ga yuborilgach `POST /api/bot/events/{id}/ack`.
  - `NEW_ORDER` -> `ADMIN_CHAT_ID`; `ORDER_STATUS_CHANGED` -> `telegramChatId`.
  - Telegram vaqtincha xato (tarmoq, 429, 5xx) -> ack yo'q, sikl to'xtaydi, keyingisida qayta uriniladi (tartib saqlanadi). 429 da `retry_after` kutiladi.
  - `NEW_ORDER` admin chatga 400/403 (admin botga `/start` yubormagan yoki `ADMIN_CHAT_ID` xato) -> ack YO'Q, sikl to'xtaydi, har siklda qayta uriniladi; 5 daqiqada bir `ERROR` log. Sozlama tuzalgach buyurtma xabari yetib boradi (yo'qolmaydi).
  - `ORDER_STATUS_CHANGED` xaridorga 400/403 (bot bloklangan) -> log + ack: navbat qotmasin. Buzuq payload (har qanday `RuntimeException`) va noma'lum `type` -> log + ack.
  - `TELEGRAM_BOT_TOKEN` berilgan bo'lsa `ADMIN_CHAT_ID` majburiy (raqam): bo'lmasa bot ishga tushmaydi (fail-fast).
  - `getUpdates` 429 da `retry_after` kutiladi (ko'pi bilan 5 daqiqa).
  - Backend o'chiq -> log, keyingi sikl. Yetkazish "kamida bir marta" (yuborib, ack'dan oldin o'chsa xabar takrorlanishi mumkin).
- **Bog'lash:** `/start KOD` (deep link `t.me/<bot>?start=KOD`) va `/link KOD` -> `POST /api/bot/telegram-link`. Faqat shaxsiy chatlar. Boshqa matn -> yo'riqnoma.
- **Telegram klienti:** to'g'ridan-to'g'ri Bot API (`getUpdates` + `sendMessage`), `TelegramBots` kutubxonasisiz: 2 ta metod uchun kutubxona ortiqcha, bazaviy URL sozlanadi (soxta server bilan sinash oson). Token URL'da bo'lgani uchun xatolar logga faqat tozalangan matn bilan chiqadi.

## Xabar namunalari

```
Yangi buyurtma #1024

Mahsulotlar:
1. iPhone 15 × 2 — 12 500 000 so'm

Jami: 25 000 000 so'm

Ism: Ali Valiyev
Telefon: +998901234567
Manzil: Toshkent, Chilonzor 9-kvartal, 12-uy
To'lov: yetkazishda
```
```
Buyurtma #1024
Yangi holat: Tasdiqlandi
```
Holatlar: Yangi, Tasdiqlandi, Yetkazilmoqda, Yetkazildi, Bekor qilindi.

## Muhit o'zgaruvchilari

| Env | Property | Izoh |
|---|---|---|
| `BACKEND_URL` | `bot.backend-url` | standart `http://localhost:8080` |
| `BOT_SERVICE_TOKEN` | `bot.service-token` | backend `X-Bot-Token`; < 32 belgi bo'lsa bot ishga tushmaydi |
| `TELEGRAM_BOT_TOKEN` | `bot.telegram-token` | bo'sh bo'lsa Telegram qismi o'chiq (ogohlantirish), bot health UP bo'lib ishga tushadi |
| `TELEGRAM_API_URL` | `bot.telegram-api-url` | standart `https://api.telegram.org`; sinovda soxta server |
| `TELEGRAM_BOT_USERNAME` | `bot.telegram-username` | |
| `ADMIN_CHAT_ID` | `bot.admin-chat-id` | yangi buyurtma xabari shu chatga; token berilsa majburiy va raqam bo'lishi shart |
| (ixtiyoriy) | `bot.poll-interval-ms` | standart 2000 |

## Ishga tushirish va sinash

```
./mvnw -q test                      # soxta backend va Telegram HTTP serverlari bilan
./mvnw -q package
java -jar target/bot-0.1.0.jar      # port 8081
curl localhost:8081/actuator/health
```
Tokensiz: `TELEGRAM_API_URL` ni soxta serverga qaratib sinash mumkin (testlar shunday ishlaydi).

## Real botda sinash

Mobil ilova hali yo'q (6-bosqich), shuning uchun hamma qadam `curl` bilan. Shartnoma: [`docs/api.md`](../docs/api.md).

1. **Bot yaratish.** Telegram'da @BotFather -> `/newbot` -> nom va username (`...bot` bilan tugaydi). U beradigan **token** va **username** ni saqlang. Token maxfiy: repoga, chatga, logga tushmasin.
2. **Admin chat ID.** Admin Telegram'da @userinfobot ga yozadi va `Id: 123456789` raqamini oladi.
3. **Admin AVVAL botga `/start` yuboradi** (`t.me/<username>` -> Start). Bu shart: aks holda bot unga yoza olmaydi va Telegram `403` qaytaradi (bot buni `ERROR` logda ko'rsatadi, buyurtma xabari yo'qolmaydi).
4. **`.env` to'ldirish** (repo ildizida, `.env.example` dan nusxa): `TELEGRAM_BOT_TOKEN`, `TELEGRAM_BOT_USERNAME`, `ADMIN_CHAT_ID`, shuningdek `POSTGRES_PASSWORD`, `JWT_SECRET`, `BOT_SERVICE_TOKEN` (>= 32 belgi), `ADMIN_PHONE`, `ADMIN_PASSWORD`.
5. **Ishga tushirish:** `docker compose up -d --build`, so'ng `docker compose logs -f bot`.
6. **Xaridor kodi.** Xaridor ro'yxatdan o'tadi (`POST /api/auth/register`) va kirib token oladi:
   ```
   B=http://localhost:8080
   TOKEN=$(curl -s $B/api/auth/login -H 'Content-Type: application/json' \
     -d '{"phone":"+998901234567","password":"maxfiy123"}' | jq -r .token)
   curl -s -X POST $B/api/me/telegram-link -H "Authorization: Bearer $TOKEN"
   ```
   Javobdagi `deepLink` (`https://t.me/<username>?start=KOD`) ni xaridor Telegram'da ochadi va Start bosadi. Bot "bog'landi" deb javob beradi. Kod 10 daqiqa amal qiladi, 5 noto'g'ri urinishdan keyin 15 daqiqa bloklanadi.
7. **Buyurtma berish** (xaridor tokeni bilan; `{id}` — katalogdagi mahsulot ID):
   ```
   curl -s -X PUT $B/api/cart/items/{id} -H "Authorization: Bearer $TOKEN" \
     -H 'Content-Type: application/json' -d '{"quantity":2}'
   curl -s -X POST $B/api/orders -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
     -d '{"customerName":"Ali Valiyev","phone":"+998901234567","address":"Toshkent, Chilonzor 9-kvartal, 12-uy"}'
   ```
   Bir necha soniyada **admin** "Yangi buyurtma #N ..." xabarini oladi (raqam, mahsulotlar, jami, ism, telefon, manzil).
8. **Holatni o'zgartirish** (admin tokeni bilan; `ADMIN_PHONE`/`ADMIN_PASSWORD` bilan login qilib oling):
   ```
   curl -s -X PATCH $B/api/admin/orders/{orderId}/status -H "Authorization: Bearer $ADMIN_TOKEN" \
     -H 'Content-Type: application/json' -d '{"status":"CONFIRMED"}'
   ```
   Bog'langan **xaridor** "Buyurtma #N / Yangi holat: Tasdiqlandi" xabarini oladi. Keyin `DELIVERING`, `DELIVERED` (yoki `CANCELLED`) ni sinab ko'ring.
9. **`docker compose logs bot` da ko'rish kerak:**
   - `Telegram long polling ishga tushdi`; `Telegram akkaunt bog'landi`;
   - `Hodisa N (NEW_ORDER) yuborildi`, `Hodisa N (ORDER_STATUS_CHANGED) yuborildi`.
   - `Admin chatga xabar yetmadi: admin botga /start yuborganini va ADMIN_CHAT_ID to'g'riligini tekshiring` — 3-qadam bajarilmagan yoki `ADMIN_CHAT_ID` xato; to'g'rilab `docker compose up -d` qiling, kutib turgan xabar o'zi yetib boradi.
   - Bot ishga tushmasa va logda `ADMIN_CHAT_ID bo'sh yoki raqam emas` bo'lsa — `.env` ni to'ldiring.
   - `WARN ... qayta uriniladi` — vaqtincha xato (backend/Telegram), o'zi tuzaladi.
