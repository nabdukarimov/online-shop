# bot

Telegram bot: yangi buyurtmada adminga (US-4.7), holat o'zgarganda xaridorga (US-4.6) xabar yuboradi.

- **Stack:** Java 21, Spring Boot 3 (web-server'siz), Telegram Bot API'ga `RestClient` orqali to'g'ridan-to'g'ri
- **Qoida:** bazaga ulanmaydi — faqat backend API (`/api/bot/**`, `X-Bot-Token`). Compose'da `db` bilan bir tarmoqda ham emas.
- **Shartnoma:** [`docs/api.md`](../docs/api.md), 6-bo'lim

## Qanday ishlaydi

| Sinf | Vazifasi |
|---|---|
| `notify/EventDispatcher` | Har 2 s `GET /api/bot/events` → Telegram'ga yuboradi → `POST .../ack` |
| `notify/MessageFormatter` | Hodisa → xabar matni (oddiy matn, `parse_mode` yo'q — ekranlash kerak emas) |
| `link/UpdateListener` | Alohida oqimda `getUpdates` (long polling, 25 s) — foydalanuvchi xabarlari |
| `link/StartCommandHandler` | `/start KOD` → `POST /api/bot/telegram-link` → javob |
| `backend/BackendClient`, `telegram/TelegramClient` | HTTP mijozlar; xatolar tokensiz xabarga o'raladi |

**Yetkazish qoidalari** (`EventDispatcher`):
- Avval yuboriladi, keyin `ack` → bot oradan o'chsa xabar takrorlanadi, lekin yo'qolmaydi («kamida bir marta»).
- Vaqtinchalik xato (tarmoq, 429, 5xx) → to'xtaydi, 2 s dan keyin shu hodisadan davom etadi; tartib buzilmaydi.
- Xaridor botni bloklagan (Telegram 400/403) → log, `ack`, keyingisiga o'tadi — navbat tiqilmaydi.
- Admin chatiga yuborib bo'lmadi → `ack` qilinmaydi: bu sozlama xatosi, `.env` tuzatilgach xabarlar yo'qolmay keladi.

**Akkauntni bog'lash:** ilova `POST /api/me/telegram-link` dan `deepLink` oladi (`https://t.me/<bot>?start=KOD`) → Telegram botga `/start KOD` yuboradi → bot kodni backend'ga beradi. Faqat shaxsiy suhbatda (guruhga bog'lansa, buyurtma xabarlarini butun guruh ko'rardi).

## Muhit o'zgaruvchilari

| O'zgaruvchi | Izoh |
|---|---|
| `BACKEND_URL` | compose'da `http://backend:8080` |
| `BOT_SERVICE_TOKEN` | majburiy, ≥ 32 belgi; backend'dagi bilan bir xil |
| `TELEGRAM_BOT_TOKEN` | majburiy; @BotFather beradi |
| `ADMIN_CHAT_ID` | majburiy, son. Admin avval botga `/start` bosishi kerak — aks holda Telegram botga birinchi bo'lib yozishga ruxsat bermaydi |

Biror majburiy qiymat bo'lmasa bot ishga tushmaydi va log'da qaysi o'zgaruvchi yo'qligi yoziladi.

## Botni yaratish
1. Telegram'da @BotFather → `/newbot` → nom va username → tokenni `.env` dagi `TELEGRAM_BOT_TOKEN` ga.
2. Username'ni (`@` siz) `TELEGRAM_BOT_USERNAME` ga — backend `deepLink` yasaydi.
3. Admin o'z chat ID'sini @userinfobot dan biladi → `ADMIN_CHAT_ID`; so'ng yangi botga `/start` bosadi.

## Testlar

```bash
./mvnw test
```
29 ta test: xabar matnlari, yetkazish qoidalari (mock), `/start` javoblari, HTTP mijozlar (`MockRestServiceServer` — sarlavhalar, xato kodlari, xatoda token chiqmasligi), sozlama tekshiruvi va Spring konteksti.
