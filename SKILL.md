---
name: online-shop
description: "Loyiha 4: Onlayn do‘kon — bot, mobil ilova va backend, Uzum va Asaxiy kabi — loyihani bosqichma-bosqich qurish tartibi. Shu loyihada keyingi bosqichni boshlash, bosqichni yakunlash yoki holatni tekshirish so'ralganda ishlatiladi."
---

# Loyiha 4: Onlayn do‘kon — bot, mobil ilova va backend, Uzum va Asaxiy kabi — ish tartibi

## Qanday ishlanadi

1. Pastdagi ro'yxatdan birinchi belgilanmagan bosqich topiladi.
2. Boshlashdan oldin bosqich rejasi qisqa aytiladi va unga tegishli TZ bandlari (CLAUDE.md) qayta o'qiladi.
3. Faqat shu bosqich bajariladi — keyingisiga o'tib ketilmaydi.
4. «Tayyor» mezoni amalda tekshiriladi (ishga tushirib, sinab ko'rib), taxmin bilan emas.
5. Natija va qanday tekshirilgani ko'rsatiladi; foydalanuvchi tasdiqlagach bosqich `[x]` qilinadi va commit taklif etiladi.

## Bosqichlar

- [x] **1. Arxitektura va dizayn**
  - Ish: Monorepo skeleti, arxitektura rasmi, ERD, API shartnomasi.
  - Tayyor: Rasm va shartnoma tasdiqlangan.
- [x] **2. Backend: katalog va auth**
  - Ish: Kategoriya, mahsulot (rasm, narx, qoldiq, qidiruv), ro'yxatdan o'tish/login, admin CRUD.
  - Tayyor: Katalog va admin CRUD Postman'da ishlaydi.
- [x] **3. Backend: savat va buyurtma**
  - Ish: Savat, buyurtma berish, holatlar, qoldiqni kamaytirish, buyurtmalar tarixi.
  - Tayyor: Qoldiqdan ortiq buyurtma rad etiladi; holat o'tishlari sinalgan.
- [x] **4. Docker Compose**
  - Ish: Backend, baza va bot uchun compose, `.env.example`.
  - Tayyor: `docker compose up` bitta buyruqda hammasini ko'taradi.
- [ ] **5. Telegram bot**
  - Ish: Yangi buyurtmada adminga, holat o'zgarganda xaridorga xabar — API orqali.
  - Tayyor: Ikkala xabarnoma real botda keladi.
- [ ] **6. Mobil ilova**
  - Ish: Katalog, qidiruv, savat, buyurtma, tarix; loading/bo'sh/xato holatlari.
  - Tayyor: Xaridor oqimi telefonda boshidan oxirigacha o'tadi.
- [ ] **7. Xavfsizlik va testlar**
  - Ish: Rate limit, token saqlash, mobil ilovada kamida 5 ta test.
  - Tayyor: Testlar yashil; xavfsizlik bandlari tekshirilgan.
- [ ] **8. Topshirish**
  - Ish: Serverga deploy, APK, bot username, README (arxitektura, ishga tushirish, test akkauntlar).
  - Tayyor: Toza mashinada README bo'yicha loyiha ko'tariladi.

## Yakuniy tekshiruv

Topshirishdan oldin CLAUDE.md'dagi «Topshirish» va «Baholash» bo'limlari band-band solishtiriladi; bajarilmagan band bo'lsa ochiq aytiladi.

## Qarorlar jurnali

Bosqichlar davomida qabul qilingan muhim tanlovlar shu yerga sana bilan yoziladi.

- 2026-12-10 — **Backend va bot: Java 21 + Spring Boot 3.** Foydalanuvchi tanlovi; bitta til — umumiy bilim, Maven, Docker image.
- 2026-12-10 — **Qoldiq buyurtma berilganda kamayadi** (atomik `UPDATE ... WHERE stock >= q`), bekor qilinganda qaytadi. TZ'dagi US-4.10 («tasdiqlanganda») bilan ziddiyat shu tarzda hal qilindi: tasdiqlashni kutish paytida bitta mahsulot ikki kishiga sotilib ketmasligi uchun.
- 2026-12-10 — **Bot hodisalarni backend'dan so'rab oladi** (outbox jadvali `notification_events` + `GET /api/bot/events`, ~2 s). Bot API mijozi bo'lib qoladi, o'chib qolsa xabar yo'qolmaydi.
- 2026-12-10 — **Admin bo'limi Flutter ilova ichida** (`ADMIN` roli bilan). Monorepo uch papkada qoladi, alohida web-panel yo'q.
- 2026-12-10 — **Savat serverda** (`cart_items`), **pul `bigint` so'mda**, mahsulot o'chirilmaydi — `active = false`.
- 2026-12-10 — **Holat o'tishi atomik** (`UPDATE ... WHERE status = :from`) — parallel bekor qilishda qoldiq ikki marta qaytmaydi.
- 2026-12-10 — **Ilovada holat yangilanishi (US-4.5):** ochiq ekranda har 30 s so'rov + pull-to-refresh. Push-xabarnoma TZ'da yo'q, Telegram xabari bor (US-4.6).
- 2026-12-10 — **Transport:** lokal — HTTP, deploy — Caddy orqali HTTPS. **APK** GitHub Release'ga yuklanadi.
- 2026-12-10 — **Kategoriya CRUD** shartnomada bor: TZ faqat «mahsulot CRUD» deydi, lekin kategoriyalarsiz US-4.1 ishlamaydi. TZ'dan tashqari mayda qo'shimchalar (admin qidiruvi, savatni to'liq tozalash, mahsulot tavsifi) olib tashlandi.
- 2026-12-10 — **Login bloki:** 5 noto'g'ri parol → 15 daqiqa (akkaunt bo'yicha) + IP bo'yicha daqiqasiga 10 so'rov.
- 2026-12-10 — **2-bosqich: JWT — jjwt kutubxonasi, HS256, 24 soat.** Rol tokenda saqlanadi va har so'rovda bazadan qayta tekshirilmaydi: rolni o'zgartiruvchi endpoint yo'q, shuning uchun qabul qilindi (rol olib tashlansa, eski token muddati tugaguncha ishlaydi).
- 2026-12-10 — **2-bosqich: IP limiti in-memory** (bitta backend nusxasi uchun yetarli). Akkaunt bloki bazada — atomik `UPDATE`, `login()` ataylab tranzaksiyasiz (401 xatosi hisoblagichni orqaga qaytarmasin).
- 2026-12-10 — **2-bosqich: qidiruv — native `name ILIKE`** (`gin_trgm_ops` indeksi ishlaydi), `% _ \` ekranlanadi. Rasm turi fayl ichidan (magic bytes), nomni server beradi.
- 2026-12-10 — **Telefon ro'yxatdan o'tganini bilish mumkin** (`409 PHONE_TAKEN`, bloklangan raqamga `423`) — o'quv loyihasi uchun ongli qabul qilindi; parolni taxmin qilish blok va IP limiti bilan cheklangan.
- 2026-12-10 — **Keyingi bosqichlarga eslatma:** 3-bosqich — admin mahsulotni tahrirlashda qoldiq buyurtma kamaytirgan qiymatni ustidan yozmasin (`@Version` yoki atomik yangilash). 8-bosqich — Caddy orqasida haqiqiy mijoz IP'si (`server.forward-headers-strategy`), aks holda login limiti hamma uchun umumiy bo'lib qoladi.
- 2026-12-10 — **3-bosqich: admin tahririda optimistik qulf** — `products.version` (V2); admin `PUT` da `version` yuboradi, eskirgan bo'lsa `409 PRODUCT_MODIFIED`. Buyurtma va bekor qilish ham `version` ni oshiradi — admin buyurtma kamaytirgan qoldiqni ustidan yoza olmaydi.
- 2026-12-10 — **3-bosqich: buyurtmada savat qatorlari `FOR UPDATE`** bilan qulflanadi (bitta savatdan ikki parallel buyurtma chiqmaydi), mahsulotlar id tartibida (deadlock yo'q).
- 2026-12-10 — **3-bosqich: bot uchun alohida security zanjiri** — `/api/bot/**` faqat `X-Bot-Token` (SHA-256 + `MessageDigest.isEqual`), JWT u yerda ishlamaydi, bot tokeni boshqa yo'llarda hech narsa bermaydi. Token berilmasa bot endpointlari doim 401.
- 2026-12-10 — **3-bosqich: Telegram bog'lash kodiga limit — in-memory, chat bo'yicha** (`TelegramLinkAttemptLimiter`): 5 urinish → 15 daqiqa `429 TOO_MANY_REQUESTS` + `Retry-After`, blokda to'g'ri kod ham rad etiladi, muvaffaqiyatda nollanadi. Urinish kod tekshirilishidan oldin atomik (`compute`) hisoblanadi — parallel so'rovlar limitni aylanib o'tmaydi. Bazada emas: bitta backend nusxasi yetarli, qayta ishga tushganda hisob yo'qolishi xavfsiz (kod 10 daqiqada eskiradi). `BOT_SERVICE_TOKEN` < 32 belgi → backend ishga tushmaydi.
- 2026-12-10 — **4-bosqich: tarmoqlar ajratilgan** — `data` (backend ↔ db) va `api` (bot ↔ backend); DB porti host'ga ochilmaydi. Bot bazani tarmoq darajasida ham ko'ra olmaydi.
- 2026-12-10 — **4-bosqich: `.env.example` da maxfiy qiymatlar bo'sh**, compose'da `${VAR:?}` — to'ldirilmagan `.env` bilan ishga tushmaydi (ma'lum namunaviy kalit bilan ishlab ketish xavfi yo'q).
- 2026-12-10 — **4-bosqich: bot skeleti** (Spring Boot, web'siz) — compose'dagi `bot` servisi real yig'ilib ishga tushishi uchun. Hozircha faqat backend'ga ulanish va `X-Bot-Token` ni tekshiradi; Telegram mantiqi — 5-bosqich. `TELEGRAM_BOT_TOKEN` hozircha ixtiyoriy, 5-bosqichda majburiy bo'ladi.
- 2026-12-10 — **5-bosqich: Telegram Bot API'ga kutubxonasiz** (`RestClient` bilan `sendMessage` va `getUpdates`). Faqat ikki metod kerak — kod kichik, har qadami ko'rinadi, `MockRestServiceServer` bilan test qilinadi. Xabarlar oddiy matn (`parse_mode` yo'q) — foydalanuvchi kiritgan nom/manzil formatlashni buzmaydi.
- 2026-12-10 — **5-bosqich: foydalanuvchi xabarlari long polling bilan** (webhook emas) — bot port ochmaydi, lokal kompyuterda ham HTTPS'siz ishlaydi.
- 2026-12-10 — **5-bosqich: yetkazish qoidalari** — yuborib keyin `ack`; vaqtinchalik xatoda to'xtab qayta urinish (tartib saqlanadi); botni bloklagan xaridor (400/403) o'tkazib yuboriladi; admin chatiga doimiy xato bo'lsa `ack` qilinmaydi (sozlama xatosi, buyurtma xabari yo'qolmasin).
- 2026-12-10 — **5-bosqich: `/start KOD` faqat shaxsiy suhbatda** — guruhga bog'lansa xaridorning buyurtma xabarlarini butun guruh ko'radi. Bot javobida «Profil → Telegram'ni bog'lash» deyiladi — 6-bosqichda ilovada shu nom bilan tugma bo'lishi kerak.
- 2026-12-10 — **5-bosqich: token log'ga tushmaydi** — Telegram tokeni URL ichida bo'lgani uchun HTTP xatolari asl istisno va matnisiz, faqat status va Telegram `description` bilan qayta o'raladi.
