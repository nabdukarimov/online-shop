# bot

Telegram bot: yangi buyurtmada adminga, holat o'zgarganda xaridorga xabar yuboradi.

- **Stack:** Java 21, Spring Boot 3.5, (5-bosqichda) TelegramBots long polling
- **Qoida:** bazaga ulanmaydi — faqat backend API (`/api/bot/**`, `X-Bot-Token`)
- **Shartnoma:** [`docs/api.md`](../docs/api.md), 6-bo'lim
- **Mas'ul agent:** `bot-dev` · Bosqich: 5

## Holat: skelet

Hozir faqat minimal skelet bor (compose'da image yig'ilib ishga tushishi uchun):
Spring Boot ilovasi, `BotProperties`, `/actuator/health`. DB/JPA/Postgres yo'q.
Telegram mantiqi (xabar yuborish, polling, akkauntni bog'lash) **5-bosqichda** yoziladi.

## Muhit o'zgaruvchilari

| Env | Property | Izoh |
|---|---|---|
| `BACKEND_URL` | `bot.backend-url` | standart `http://localhost:8080` |
| `BOT_SERVICE_TOKEN` | `bot.service-token` | backend `X-Bot-Token` |
| `TELEGRAM_BOT_TOKEN` | `bot.telegram-token` | bo'sh bo'lsa ogohlantirish, ilova ishlaydi |
| `TELEGRAM_BOT_USERNAME` | `bot.telegram-username` | |
| `ADMIN_CHAT_ID` | `bot.admin-chat-id` | |

## Ishga tushirish

```
./mvnw -q package
java -jar target/bot-0.1.0.jar     # port 8081
curl localhost:8081/actuator/health
```
