# Arxitektura

Bitta backend TZ'dagi uchta mijozga xizmat qiladi: **mobil ilova**, **Telegram bot** va **admin paneli**. Admin paneli alohida dastur emas — Flutter ilova ichidagi bo'lim, `ADMIN` roli bilan kirilganda ochiladi. Shuning uchun amalda ikkita mijoz dasturi bor: ilova va bot.
Ma'lumotlar bazasiga faqat backend ulanadi.

## 1. Komponentlar

```mermaid
flowchart LR
    subgraph Mijozlar
        M["📱 Flutter ilova<br/>xaridor + admin bo'limi"]
        TG["✈️ Telegram<br/>admin va xaridorlar"]
    end

    subgraph DC["Docker Compose"]
        B["⚙️ backend<br/>Java 21 · Spring Boot<br/>:8080"]
        DB[("🐘 PostgreSQL 16<br/>db")]
        BOT["🤖 bot<br/>Java 21 · Spring Boot"]
        V[("📁 uploads volume<br/>mahsulot rasmlari")]
    end

    M -- "HTTP(S) · JSON<br/>Authorization: Bearer JWT" --> B
    B -- "JPA / Flyway" --> DB
    B --- V
    BOT -- "REST · X-Bot-Token<br/>hodisalarni so'rash, ack" --> B
    BOT -- "Bot API" --> TG
    TG -. "/start &lt;kod&gt;" .-> BOT
```

| Komponent | Vazifasi | Kim bilan gaplashadi |
|---|---|---|
| **backend** | Biznes qoidalar: katalog, auth, savat, buyurtma, holatlar, qoldiq, xabarnoma hodisalari | DB, rasm papkasi |
| **db** | Yagona ma'lumot manbai | faqat backend |
| **bot** | Hodisalarni backend'dan olib, Telegram'ga yuboradi; akkauntni bog'laydi | backend API, Telegram |
| **mobile** | Xaridor oqimi; `ADMIN` roli bilan kirilsa — admin bo'limi | backend API |

## 2. Buyurtma berish oqimi

```mermaid
sequenceDiagram
    autonumber
    actor X as Xaridor (ilova)
    participant B as backend
    participant DB as PostgreSQL
    participant BOT as bot
    actor A as Admin (Telegram)

    X->>B: POST /api/orders {ism, telefon, manzil}
    B->>DB: BEGIN
    loop savatdagi har mahsulot (id bo'yicha tartiblangan)
        B->>DB: UPDATE products SET stock = stock - q<br/>WHERE id = ? AND stock >= q AND active
        alt 0 qator yangilandi
            B->>DB: ROLLBACK
            B-->>X: 409 INSUFFICIENT_STOCK yoki PRODUCT_UNAVAILABLE
        end
    end
    B->>DB: INSERT orders, order_items (narx va nom nusxasi)
    B->>DB: DELETE cart_items
    B->>DB: INSERT notification_events (NEW_ORDER)
    B->>DB: COMMIT
    B-->>X: 201 {id, status: NEW}

    loop har ~2 soniyada
        BOT->>B: GET /api/bot/events
    end
    B-->>BOT: [NEW_ORDER #id ...]
    BOT->>A: 🆕 Buyurtma #id: mahsulotlar, summa, manzil
    BOT->>B: POST /api/bot/events/{id}/ack
```

**Nega shunday:**
- **Atomik `UPDATE ... WHERE stock >= q`** — ikki xaridor oxirgi bitta mahsulotni bir vaqtda olsa, PostgreSQL qatorni qulflaydi va ikkinchi `UPDATE` 0 qator qaytaradi → ikkinchi buyurtma rad etiladi. Alohida «o'qib, keyin yozish» bo'lsa, ikkalasi ham o'tib ketardi.
- **Mahsulotlar id bo'yicha tartibda** yangilanadi — ikki buyurtma bir xil mahsulotlarni teskari tartibda qulflab, deadlock bo'lib qolmasligi uchun.
- **Hodisa buyurtma bilan bitta tranzaksiyada** (`notification_events`, «outbox» usuli) — buyurtma saqlansa, xabar ham albatta yuboriladi; bot o'chib qolsa, yoqilgach yetkazilmagan hodisalarni oladi.
- **Yetkazish «kamida bir marta» (at-least-once).** Bot xabarni yuborib, `ack` qilishdan oldin o'chib qolsa, keyin xabar takror ketadi. Xabar yo'qolgandan ko'ra takrorlangani yaxshi, shuning uchun shu tanlandi.
- **Bot so'rab turadi (polling)** — bot faqat API mijozi bo'lib qoladi, backend bot manzilini bilishi shart emas. 2 soniyalik interval US-4.7 dagi «bir necha soniyada» talabiga mos.

## 3. Buyurtma holatlari

```mermaid
stateDiagram-v2
    [*] --> NEW: buyurtma berildi<br/>(qoldiq kamayadi)
    NEW --> CONFIRMED: admin tasdiqladi
    CONFIRMED --> DELIVERING: yo'lga chiqdi
    DELIVERING --> DELIVERED: yetkazildi
    NEW --> CANCELLED: bekor qilindi<br/>(qoldiq qaytadi)
    CONFIRMED --> CANCELLED: bekor qilindi<br/>(qoldiq qaytadi)
    DELIVERING --> CANCELLED: bekor qilindi<br/>(qoldiq qaytadi)
    DELIVERED --> [*]
    CANCELLED --> [*]
```

| Kod | Ilovada | Keyingi ruxsat etilgan holatlar |
|---|---|---|
| `NEW` | Yangi | `CONFIRMED`, `CANCELLED` |
| `CONFIRMED` | Tasdiqlandi | `DELIVERING`, `CANCELLED` |
| `DELIVERING` | Yetkazilmoqda | `DELIVERED`, `CANCELLED` |
| `DELIVERED` | Yetkazildi | — (bekor qilib bo'lmaydi, US-4.8) |
| `CANCELLED` | Bekor qilindi | — |

- **Qoldiq qachon kamayadi:** US-4.10 «tasdiqlanganda» deydi, lekin qoldiq buyurtma *berilganda* kamayadi (bekor qilinganda qaytadi) — tasdiqlashni kutish paytida bitta mahsulot ikki kishiga sotilib ketmasligi uchun (SKILL.md, qarorlar jurnali, 2026-12-10).
- Holatni faqat **admin** o'zgartiradi. Ruxsat etilmagan o'tish → `409 INVALID_STATUS_TRANSITION`.
- Qadam o'tkazib yuborilmaydi (`NEW → DELIVERED` mumkin emas).
- **O'tish atomik:** `UPDATE orders SET status = :to WHERE id = :id AND status = :from`. 0 qator yangilansa, demak boshqa so'rov holatni allaqachon o'zgartirgan → `409`. Shu sababli ikkita parallel «Bekor qilish» qoldiqni ikki marta qaytara olmaydi. Holat o'zgarishi va qoldiq qaytarilishi bitta tranzaksiyada bajariladi.
- Har muvaffaqiyatli o'tishda, **xaridor Telegram'ni bog'lagan bo'lsa**, `ORDER_STATUS_CHANGED` hodisasi yoziladi → bot xaridorga xabar yuboradi (US-4.6). Bog'lanmagan bo'lsa hodisa yozilmaydi, aks holda navbatda yetkazib bo'lmaydigan hodisalar to'planib qolardi.
- **Ilovada yangilanish (US-4.5):** buyurtmalar tarixi va buyurtma ekrani ochiq turganda ilova har 30 soniyada qayta so'raydi. Ekran ochilganda va pull-to-refresh'da ham yangilanadi.

## 4. Xavfsizlik

| Talab | Yechim |
|---|---|
| Parollar hash | BCrypt (Spring Security `PasswordEncoder`) |
| Login'ga rate limit (US-4.12) | Akkaunt bo'yicha: 5 ta ketma-ket noto'g'ri parol → 15 daqiqa blok (`423`). IP bo'yicha: daqiqasiga 10 ta login so'rovi (`429`) |
| Autentifikatsiya | JWT (HS256), muddati 24 soat; `JWT_SECRET` `.env` dan |
| Avtorizatsiya | Rollar: `CUSTOMER`, `ADMIN`; bot — alohida `X-Bot-Token` (`BOT_SERVICE_TOKEN`). Xaridor faqat o'z buyurtmasini ko'radi — boshqasiniki `404` |
| Maxfiy kalitlar | Faqat `.env` (gitignore'da); repoda `.env.example` |
| Token telefonda | `flutter_secure_storage` (Android Keystore / iOS Keychain) |
| Transport | Lokal ishga tushirishda HTTP (`:8080`; Android'da faqat debug build uchun cleartext ruxsati). Serverga deployda (8-bosqich) backend oldida HTTPS reverse-proxy (Caddy) turadi va APK `https://` manzil bilan yig'iladi |
| Bot ↔ DB | Bot konteyneriga DB o'zgaruvchilari berilmaydi |

## 5. Ishga tushirish (Docker Compose)

```bash
cp .env.example .env        # bo'sh qiymatlarni to'ldiring (pastga qarang)
docker compose up -d --build
docker compose ps           # db va backend — healthy, bot — Up
```

Tartib: `db` (`pg_isready` → healthy) → `backend` (`/actuator/health` → healthy) → `bot`.
Backend `http://localhost:${BACKEND_PORT:-8080}` da ochiladi.

| Qaror | Nega |
|---|---|
| Ikki tarmoq: `data` (backend ↔ db) va `api` (bot ↔ backend) | Bot `db` konteynerini hatto nomi bo'yicha topa olmaydi. «Bot bazaga ulanmaydi» qoidasi kod darajasida emas, infratuzilma darajasida ham kafolatlanadi |
| DB porti host'ga ochilmaydi | Bazaga faqat backend ulanadi |
| `.env.example` da parol va kalitlar bo'sh, compose'da `${VAR:?...}` | `.env` to'ldirilmasa compose aniq xato bilan to'xtaydi. Hammaga ma'lum «change-me» kalit bilan ishlab ketish imkoni yo'q |
| Multi-stage Dockerfile (Maven → `eclipse-temurin:21-jre`), `app` foydalanuvchisi | Image kichik, ichida manba kodi va kompilyator yo'q, jarayon root emas |
| Nomlangan volume'lar: `db-data`, `uploads` | `docker compose down` dan keyin ham ma'lumot va rasmlar saqlanadi (`down -v` ularni o'chiradi) |
| Image yig'ishda testlar o'tkazilmaydi | Backend testlari haqiqiy PostgreSQL talab qiladi; ular alohida ishga tushiriladi (`backend/README.md`) |

Kalitlarni yaratish: `openssl rand -hex 32` (`JWT_SECRET` va `BOT_SERVICE_TOKEN` uchun — har biriga alohida).
Telegram sozlamalari (`TELEGRAM_BOT_TOKEN`, `TELEGRAM_BOT_USERNAME`, `ADMIN_CHAT_ID`) — [`bot/README.md`](../bot/README.md).

> **Diqqat:** PostgreSQL parolni faqat `db-data` volume birinchi marta yaratilganda o'rnatadi. Keyin `.env` da `POSTGRES_PASSWORD` o'zgartirilsa, backend `password authentication failed` bilan to'xtaydi. Ma'lumot kerak bo'lmasa: `docker compose down -v` (bazani o'chiradi!), aks holda eski parolni qaytaring.
