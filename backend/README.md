# backend

REST API: katalog, auth, savat, buyurtma, admin va bot uchun endpointlar.

- **Stack:** Java 21, Spring Boot 3.5, Spring Security (JWT, jjwt), Spring Data JPA, Flyway, PostgreSQL 16
- **Shartnoma:** [`docs/api.md`](../docs/api.md) · **Sxema:** [`docs/erd.md`](../docs/erd.md)
- **Postman:** [`postman_collection.json`](postman_collection.json) — o'zgaruvchilar `baseUrl`, `adminPhone`, `adminPassword` (ilovadagi `ADMIN_PHONE`/`ADMIN_PASSWORD` bilan bir xil); tokenlar va id'lar skriptlar orqali to'ldiriladi. Toza bazada ham, qayta-qayta ham ishlaydi: `cd backend && npx -y newman run postman_collection.json --env-var botToken=<BOT_SERVICE_TOKEN>` (rasm `postman/test-image.png` nisbiy yo'l bilan olinadi).
- **Mas'ul agent:** `backend-dev` · Bosqichlar: 2, 3
- **Qoldiq:** US-4.10 «tasdiqlanganda kamayadi» deydi, lekin qoldiq buyurtma *berilganda* kamayadi (bekor qilinganda qaytadi) — tasdiqlashni kutish paytida bitta mahsulot ikki kishiga sotilib ketmasligi uchun (SKILL.md, qarorlar jurnali, 2026-12-10).

## Muhit o'zgaruvchilari

| O'zgaruvchi | Majburiy | Izoh |
|---|---|---|
| `DB_URL` | yo'q | default `jdbc:postgresql://localhost:5432/shop` |
| `DB_USER`, `DB_PASSWORD` | ha | |
| `JWT_SECRET` | ha | kamida 32 belgi; berilmasa ilova ishga tushmaydi |
| `ADMIN_PHONE`, `ADMIN_PASSWORD` | yo'q | berilsa va admin hali yo'q bo'lsa — birinchi ishga tushishda admin yaratiladi |
| `UPLOAD_DIR` | yo'q | mahsulot rasmlari, default `./uploads` |
| `BOT_SERVICE_TOKEN` | yo'q | bot `X-Bot-Token` sarlavhasida yuboradi; kamida 32 belgi (qisqa bo'lsa ilova ishga tushmaydi); berilmasa `/api/bot/**` har doim 401 (log'da ogohlantirish) |
| `TELEGRAM_BOT_USERNAME` | yo'q | `POST /api/me/telegram-link` javobidagi `deepLink` uchun; berilmasa `deepLink: null` |

## Ishga tushirish (lokal)

```bash
export DB_USER=... DB_PASSWORD=... JWT_SECRET=$(openssl rand -hex 32)
export ADMIN_PHONE=+998900000001 ADMIN_PASSWORD=...
./mvnw spring-boot:run
```

## Testlar

Integratsiya testlari haqiqiy PostgreSQL'da ishlaydi (`shop_test` bazasi, `src/test/resources/application-test.yml`).
Boshqa bazaga `DB_URL`/`DB_USER`/`DB_PASSWORD` env bilan yo'naltiriladi.

```bash
./mvnw test
```
