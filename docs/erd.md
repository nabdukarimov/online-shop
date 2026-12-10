# Ma'lumotlar bazasi (ERD)

PostgreSQL 16. Sxema Flyway migratsiyalari bilan yaratiladi (`backend/src/main/resources/db/migration`).

```mermaid
erDiagram
    users ||--o{ cart_items : "savatida"
    users ||--o{ orders : "beradi"
    users ||--o{ telegram_link_codes : "bog'lash kodi"
    categories ||--o{ products : "o'z ichiga oladi"
    products ||--o{ cart_items : ""
    products ||--o{ order_items : ""
    orders ||--|{ order_items : "tarkibi"
    orders ||--o{ notification_events : "hodisalar"

    users {
        bigint id PK
        varchar full_name
        varchar phone UK "+998XXXXXXXXX"
        varchar password_hash "BCrypt"
        varchar role "CUSTOMER | ADMIN"
        bigint telegram_chat_id UK "NULL — bog'lanmagan"
        int failed_login_count
        timestamptz locked_until "NULL — blok yo'q"
        timestamptz created_at
    }
    categories {
        bigint id PK
        varchar name UK
    }
    products {
        bigint id PK
        bigint category_id FK
        varchar name
        bigint price "so'm, >= 0"
        int stock ">= 0"
        varchar image_path "NULL"
        boolean active "false — o'chirilgan"
        timestamptz created_at
        timestamptz updated_at
    }
    cart_items {
        bigint id PK
        bigint user_id FK
        bigint product_id FK
        int quantity "> 0"
    }
    orders {
        bigint id PK
        bigint user_id FK
        varchar status "NEW | CONFIRMED | DELIVERING | DELIVERED | CANCELLED"
        varchar customer_name
        varchar phone
        varchar address
        varchar payment_method "CASH_ON_DELIVERY"
        bigint total_amount "so'm"
        timestamptz created_at
        timestamptz updated_at
    }
    order_items {
        bigint id PK
        bigint order_id FK
        bigint product_id FK
        varchar product_name "nusxa"
        bigint unit_price "nusxa"
        int quantity "> 0"
    }
    notification_events {
        bigint id PK
        varchar type "NEW_ORDER | ORDER_STATUS_CHANGED"
        bigint order_id FK
        jsonb payload
        timestamptz created_at
        timestamptz delivered_at "NULL — hali yuborilmagan"
    }
    telegram_link_codes {
        varchar code PK
        bigint user_id FK
        timestamptz expires_at
    }
```

## Cheklovlar (constraint'lar)

| Jadval | Cheklov | Nega |
|---|---|---|
| `products` | `CHECK (price >= 0)`, `CHECK (stock >= 0)` | US-4.9 — kod xato qilsa ham baza manfiy qiymatni qabul qilmaydi; qoldiq hech qachon minusga tushmaydi |
| `cart_items` | `UNIQUE (user_id, product_id)`, `CHECK (quantity > 0)` | Bir mahsulot savatda bir qator; miqdor o'zgartiriladi |
| `order_items` | `CHECK (quantity > 0)` | — |
| `orders` | `CHECK (status IN (...))`, `CHECK (payment_method = 'CASH_ON_DELIVERY')` | Faqat yetkazishda to'lov |
| `users` | `UNIQUE (phone)` | Login telefon raqami bilan |
| `users` | `UNIQUE (telegram_chat_id)` | Bitta Telegram bitta akkauntga bog'lanadi |
| `products` | `category_id` FK, `ON DELETE RESTRICT` | Mahsuloti bor kategoriya o'chmaydi → `409 CATEGORY_NOT_EMPTY` |

## Indekslar

- `products (category_id) WHERE active` — kategoriya bo'yicha katalog
- `products USING gin (name gin_trgm_ops)` (`pg_trgm` kengaytmasi) — nom bo'yicha qidiruv `name ILIKE '%so''z%'` shu indeksdan foydalanadi
- `orders (user_id, created_at DESC)` — xaridor tarixi
- `orders (status, created_at DESC)` — admin ro'yxati
- `notification_events (id) WHERE delivered_at IS NULL` — bot uchun yetkazilmagan hodisalar

## Dizayn qarorlari

- **Pul — `bigint` so'mda.** `double` yaxlitlash xatosi beradi; tiyin ishlatilmaydi.
- **`order_items` da nom va narx nusxasi.** Admin keyin narxni o'zgartirsa ham, eski buyurtma summasi o'zgarmaydi.
- **Mahsulot o'chirilmaydi, `active = false` bo'ladi.** Unga eski buyurtmalar bog'langan; katalogda faqat `active` mahsulotlar ko'rinadi.
- **Savat alohida jadval emas — `cart_items`.** Har foydalanuvchida bitta savat bor, shuning uchun qo'shimcha `carts` jadvali kerak emas.
- **Bog'lash kodi bir martalik** — ishlatilgach `telegram_link_codes` dan o'chiriladi; yangi kod so'ralsa, foydalanuvchining eski kodi o'chadi.
- **Login bloki `users` jadvalida** (`failed_login_count`, `locked_until`) — konteyner qayta ishga tushsa ham blok saqlanadi.
