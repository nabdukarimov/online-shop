# Onlayn do'kon

Mobil ilova (Flutter), backend (Spring Boot + PostgreSQL) va Telegram bot. Arxitektura: `docs/architecture.md`, API: `docs/api.md`.

## Ishga tushirish (Docker Compose)

Kerak: Docker va Docker Compose v2.

```bash
cp .env.example .env          # 1. sozlama faylini yaratish
# 2. .env ni to'ldirish: POSTGRES_PASSWORD, JWT_SECRET, BOT_SERVICE_TOKEN, Telegram qiymatlari
#    (kalit yaratish: openssl rand -hex 32)
docker compose up -d --build  # 3. db -> backend -> bot, bitta buyruq
```

Tekshirish:

```bash
docker compose ps                         # hammasi healthy
curl localhost:8080/actuator/health       # {"status":"UP"}
docker compose logs -f backend            # loglar
```

To'xtatish (ma'lumot saqlanadi): `docker compose down`.
Ma'lumotni ham o'chirish (ehtiyot bo'ling: baza va rasmlar yo'qoladi): `docker compose down -v`.

Ma'lumotlar nomlangan volume'larda: `pgdata` (baza) va `uploads` (mahsulot rasmlari).
Backend `http://localhost:8080` da; baza hostga ochilmaydi, bot bazaga ulanmaydi.
Boshlang'ich admin: `.env` dagi `ADMIN_PHONE` / `ADMIN_PASSWORD` (deploy'da parolni almashtiring).

> `POSTGRES_PASSWORD` faqat baza birinchi marta yaratilganda o'rnatiladi. Keyin `.env` da o'zgartirsangiz, backend bazaga ulana olmaydi — eski parolni qaytaring yoki `docker compose down -v` bilan bazani qayta yarating (ma'lumot o'chadi).
