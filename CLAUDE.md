# Loyiha 4: Onlayn do‘kon — bot, mobil ilova va backend, Uzum va Asaxiy kabi

PDP «AI full course» — 4-modul loyihasi (Telegram bot, Docker va mobil ilovani backendga ulash).

## Stack

Backend API + PostgreSQL, Flutter mobil ilova, Telegram bot, Docker Compose

## Bu loyihaning qat'iy qoidalari

- Monorepo: `backend/`, `bot/`, `mobile/` — har biri alohida papkada.
- Bot bazaga TO'G'RIDAN-TO'G'RI ulanmaydi — faqat backend API orqali.
- Qoldiq buyurtma berilganda kamayadi; qoldiq tugasa sotib bo'lmaydi (bir vaqtdagi ikki buyurtma holati ham hisobga olinadi).
- Buyurtma holatlari faqat ruxsat etilgan o'tishlar bo'yicha o'zgaradi.
- Parollar hash, login'ga rate limit, maxfiy kalitlar `.env`da; `.env.example` repoda turadi.
- Mobil ilovada har ekranda loading, bo'sh holat va xato holati bor; token xavfsiz saqlanadi.
- Haqiqiy onlayn to'lov YO'Q — faqat yetkazishda to'lov.

## Umumiy ish qoidalari

- Bosqichma-bosqich ishlanadi: bir vaqtda faqat bitta bosqich. Tartib va tayyorlik mezonlari — @SKILL.md.
- TZ'da yo'q funksiya qo'shilmaydi; «Bu loyihada kerak emas» bo'limidagi narsalar taklif ham qilinmaydi.
- Bu o'quv loyiha va himoyada kodni tushuntirish kerak: har o'zgarishdan keyin nima va nega qilingani qisqa tushuntiriladi.
- Har bosqich oxirida mazmunli commit; commit faqat foydalanuvchi so'raganda yoki tasdiqlaganda qilinadi.
- Javoblar o'zbek tilida.

## Texnik topshiriq (TZ)

Manba: kurs dasturi. Quyidagi matn TZ'ning o'zi — o'zgartirilmaydi.

### Loyiha 4 — Onlayn do‘kon: bot, mobil ilova va backend

- **Daraja:** O‘rta+ (4/6)
- **Ish shakli:** individual

#### Loyiha haqida

- Kichik do‘kon uchun buyurtma tizimi: xaridor mobil ilovadan buyurtma beradi, Telegram bot xabar yuboradi.
- Bitta backend bir nechta mijozga xizmat qiladi: mobil ilova, bot va admin paneli.
- Barcha servislar Docker Compose bilan birga ishga tushadi.

#### Foydalanuvchilar

- Xaridor — mobil ilovada mahsulot tanlaydi va buyurtma beradi.
- Admin (do‘kon egasi) — mahsulotlar va buyurtmalarni boshqaradi.
- Telegram bot — xaridor va adminga buyurtma haqida xabar beradi.

#### Asosiy funksiyalar

- Mahsulotlar katalogi: kategoriyalar, rasm, narx, qoldiq va qidiruv.
- Savatga qo‘shish, miqdorni o‘zgartirish va savatni ko‘rish.
- Buyurtma berish: ism, telefon, manzil va yetkazishda to‘lov.
- Buyurtma holatlari: yangi, tasdiqlandi, yetkazilmoqda, yetkazildi, bekor qilindi.
- Buyurtma berilganda ombordagi qoldiq kamayadi, qoldiq tugasa sotib bo‘lmaydi.
- Bot: yangi buyurtma kelganda adminga xabar yuboradi.
- Bot: holat o‘zgarganda xaridorga xabar yuboradi.
- Admin: mahsulot CRUD va buyurtmalar ro‘yxati (CRM ko‘rinishi).
- Xaridor: o‘z buyurtmalari tarixi va holatini ko‘rish.

#### Texnik talablar

- Flutter mobil ilova backend API’ga ulanadi, token xavfsiz saqlanadi.
- Telegram bot backend API orqali ishlaydi, to‘g‘ridan-to‘g‘ri bazaga ulanmaydi.
- Backend, baza va bot Docker Compose bilan bitta buyruqda ishga tushadi.
- Xavfsizlik: parollar hash qilinadi, login’ga rate limit, maxfiy kalitlar .env’da.
- Mobil ilovada kamida 5 ta test (unit yoki widget).
- Loading, bo‘sh holat va xato holatlari har ekranda ko‘rsatiladi.

#### Bu loyihada kerak emas

- Haqiqiy onlayn to‘lov — faqat yetkazishda to‘lov.
- Do‘konga chiqarish majburiy emas: APK yetarli, App Store yoki Play Market — bonus.

#### Topshirish

- GitHub repository: backend, bot va mobil ilova.
- docker-compose fayli va .env namunasi (.env.example).
- APK fayli va bot username’i.
- README: arxitektura rasmi, ishga tushirish va test akkauntlar.

#### Baholash

- Backend va biznes qoidalar (holatlar, qoldiq) — 20 ball.
- Mobil ilova (katalog, savat, buyurtma) — 25 ball.
- Telegram bot va xabarnomalar — 15 ball.
- Docker Compose bilan ishga tushirish — 15 ball.
- Xavfsizlik va testlar — 15 ball.
- Hujjat va himoya — 10 ball.

#### User story’lar

- **US-4.1.** Xaridor sifatida men mahsulotlarni kategoriya bo‘yicha ko‘rishni xohlayman, toki keraklisini tez topay.
  - Har mahsulotda rasm, nom va narx bor.
  - Qoldig‘i tugagan mahsulotda «mavjud emas» yozuvi chiqadi.
- **US-4.2.** Xaridor sifatida men mahsulotni nomi bo‘yicha qidirishni xohlayman, toki ro‘yxatni oxirigacha aylantirmay.
  - Qidiruv yozish davomida natija beradi.
  - Natija bo‘lmasa tushunarli bo‘sh holat ko‘rsatiladi.
- **US-4.3.** Xaridor sifatida men mahsulotni savatga qo‘shishni xohlayman, toki bir nechta narsani birga sotib olay.
  - Miqdorni oshirish va kamaytirish mumkin.
  - Savatdagi jami summa darhol yangilanadi.
- **US-4.4.** Xaridor sifatida men buyurtma berishni xohlayman, toki mahsulot uyimga yetkazilsin.
  - Ism, telefon va manzil majburiy.
  - Buyurtmadan so‘ng uning raqami va holati ko‘rsatiladi.
- **US-4.5.** Xaridor sifatida men buyurtmam holatini ko‘rishni xohlayman, toki qachon kelishini bilay.
  - Barcha buyurtmalar tarixi sana bo‘yicha ko‘rinadi.
  - Holat o‘zgarganda ilovada ham yangilanadi.
- **US-4.6.** Xaridor sifatida men Telegram orqali holat xabarini olishni xohlayman, toki ilovani doim ochib turmay.
  - Akkaunt bot bilan bog‘langan bo‘lsa xabar keladi.
  - Xabarda buyurtma raqami va yangi holati bor.
- **US-4.7.** Admin sifatida men yangi buyurtma haqida botdan darhol xabar olishni xohlayman, toki tez javob beray.
  - Xabarda mahsulotlar, summa va manzil bor.
  - Xabar buyurtmadan keyin bir necha soniyada keladi.
- **US-4.8.** Admin sifatida men buyurtma holatini o‘zgartirishni xohlayman, toki xaridor jarayonni bilib tursin.
  - Holat faqat to‘g‘ri tartibda o‘zgaradi: yangi → tasdiqlandi → yetkazilmoqda → yetkazildi.
  - Yetkazilgan buyurtmani bekor qilib bo‘lmaydi.
- **US-4.9.** Admin sifatida men mahsulot qo‘shish va tahrirlashni xohlayman, toki katalog doim yangi bo‘lsin.
  - Narx va qoldiq manfiy bo‘lishi mumkin emas.
  - Faqat admin roli mahsulotni o‘zgartira oladi.
- **US-4.10.** Do‘kon egasi sifatida men qoldiq avtomatik kamayishini xohlayman, toki yo‘q mahsulotni sotib qo‘ymay.
  - Buyurtma tasdiqlanganda qoldiq kamayadi.
  - Bekor qilinganda qoldiq qaytadi.
- **US-4.11.** Dasturchi sifatida men hamma servisni bitta buyruq bilan ishga tushirishni xohlayman, toki loyihani tez sozlay.
  - docker compose up bilan backend, baza va bot ishga tushadi.
  - Maxfiy kalitlar faqat .env faylida turadi.
- **US-4.12.** Xaridor sifatida men akkauntim xavfsiz bo‘lishini xohlayman, toki birov mening nomimdan buyurtma bermasin.
  - Ko‘p marta noto‘g‘ri parol kiritilsa vaqtincha bloklanadi.
  - Token telefonda xavfsiz xotirada saqlanadi.
