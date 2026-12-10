# bot

Telegram bot: yangi buyurtmada adminga, holat o'zgarganda xaridorga xabar yuboradi.

- **Stack:** Java 21, Spring Boot 3, TelegramBots (long polling)
- **Qoida:** bazaga ulanmaydi — faqat backend API (`/api/bot/**`, `X-Bot-Token`)
- **Shartnoma:** [`docs/api.md`](../docs/api.md), 6-bo'lim
- **Mas'ul agent:** `bot-dev` · Bosqich: 5

## Hozirgi holat (4-bosqich skeleti)

`BackendConnectionCheck` har 30 soniyada `GET /api/bot/events?limit=1` so'raydi (faqat o'qish, `ack` yo'q). Shu bilan compose'da bot backend'ni topa olishi va `X-Bot-Token` to'g'riligi tekshiriladi. Natija log'da: `OK: backend ulandi...` yoki `XATO: ...`.
Telegram'ga xabar yuborish va akkauntni bog'lash 5-bosqichda qo'shiladi.

## Muhit o'zgaruvchilari

| O'zgaruvchi | Izoh |
|---|---|
| `BACKEND_URL` | compose'da `http://backend:8080` |
| `BOT_SERVICE_TOKEN` | majburiy; backend'dagi bilan bir xil |
| `TELEGRAM_BOT_TOKEN`, `ADMIN_CHAT_ID` | 5-bosqichda ishlatiladi |
