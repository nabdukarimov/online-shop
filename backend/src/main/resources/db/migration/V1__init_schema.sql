-- Butun sxema bitta joyda (docs/erd.md). 3-bosqichda faqat kod qo'shiladi.

CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- Foydalanuvchilar. Login bloki shu yerda saqlanadi: konteyner qayta ishga tushsa ham blok yo'qolmaydi.
CREATE TABLE users (
    id                 BIGSERIAL PRIMARY KEY,
    full_name          VARCHAR(100) NOT NULL,
    phone              VARCHAR(13)  NOT NULL,
    password_hash      VARCHAR(100) NOT NULL,
    role               VARCHAR(20)  NOT NULL,
    telegram_chat_id   BIGINT,
    failed_login_count INT          NOT NULL DEFAULT 0,
    locked_until       TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_users_phone UNIQUE (phone),
    CONSTRAINT uq_users_telegram_chat_id UNIQUE (telegram_chat_id),
    CONSTRAINT ck_users_role CHECK (role IN ('CUSTOMER', 'ADMIN')),
    CONSTRAINT ck_users_failed_login_count CHECK (failed_login_count >= 0)
);

CREATE TABLE categories (
    id   BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    CONSTRAINT uq_categories_name UNIQUE (name)
);

-- Mahsulot o'chirilmaydi (active = false): unga eski buyurtmalar bog'langan.
-- CHECK'lar — kod xato qilsa ham narx/qoldiq manfiy bo'lmaydi (US-4.9).
CREATE TABLE products (
    id          BIGSERIAL PRIMARY KEY,
    category_id BIGINT       NOT NULL REFERENCES categories (id) ON DELETE RESTRICT,
    name        VARCHAR(200) NOT NULL,
    price       BIGINT       NOT NULL,
    stock       INT          NOT NULL,
    image_path  VARCHAR(255),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_products_price CHECK (price >= 0),
    CONSTRAINT ck_products_stock CHECK (stock >= 0)
);

CREATE INDEX ix_products_category_active ON products (category_id) WHERE active;
-- name ILIKE '%so''z%' qidiruvi shu indeksdan foydalanadi.
CREATE INDEX ix_products_name_trgm ON products USING gin (name gin_trgm_ops);

-- Savat: har foydalanuvchida bitta savat, alohida carts jadvali kerak emas.
CREATE TABLE cart_items (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    product_id BIGINT NOT NULL REFERENCES products (id) ON DELETE RESTRICT,
    quantity   INT    NOT NULL,
    CONSTRAINT uq_cart_items_user_product UNIQUE (user_id, product_id),
    CONSTRAINT ck_cart_items_quantity CHECK (quantity > 0)
);

CREATE TABLE orders (
    id             BIGSERIAL PRIMARY KEY,
    user_id        BIGINT       NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    status         VARCHAR(20)  NOT NULL,
    customer_name  VARCHAR(100) NOT NULL,
    phone          VARCHAR(13)  NOT NULL,
    address        VARCHAR(255) NOT NULL,
    payment_method VARCHAR(30)  NOT NULL DEFAULT 'CASH_ON_DELIVERY',
    total_amount   BIGINT       NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_orders_status CHECK (status IN ('NEW', 'CONFIRMED', 'DELIVERING', 'DELIVERED', 'CANCELLED')),
    CONSTRAINT ck_orders_payment_method CHECK (payment_method = 'CASH_ON_DELIVERY'),
    CONSTRAINT ck_orders_total_amount CHECK (total_amount >= 0)
);

CREATE INDEX ix_orders_user_created ON orders (user_id, created_at DESC);
CREATE INDEX ix_orders_status_created ON orders (status, created_at DESC);

-- Nom va narx nusxasi: admin keyin narxni o'zgartirsa ham eski buyurtma summasi o'zgarmaydi.
CREATE TABLE order_items (
    id           BIGSERIAL PRIMARY KEY,
    order_id     BIGINT       NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    product_id   BIGINT       NOT NULL REFERENCES products (id) ON DELETE RESTRICT,
    product_name VARCHAR(200) NOT NULL,
    unit_price   BIGINT       NOT NULL,
    quantity     INT          NOT NULL,
    CONSTRAINT ck_order_items_quantity CHECK (quantity > 0),
    CONSTRAINT ck_order_items_unit_price CHECK (unit_price >= 0)
);

CREATE INDEX ix_order_items_order ON order_items (order_id);

-- Bot uchun hodisalar navbati (outbox): bot faqat API orqali o'qiydi.
CREATE TABLE notification_events (
    id           BIGSERIAL PRIMARY KEY,
    type         VARCHAR(30) NOT NULL,
    order_id     BIGINT      NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    payload      JSONB       NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    delivered_at TIMESTAMPTZ,
    CONSTRAINT ck_notification_events_type CHECK (type IN ('NEW_ORDER', 'ORDER_STATUS_CHANGED'))
);

CREATE INDEX ix_notification_events_pending ON notification_events (id) WHERE delivered_at IS NULL;

-- Telegram bog'lash kodi: bir martalik, ishlatilgach o'chiriladi.
CREATE TABLE telegram_link_codes (
    code       VARCHAR(16) PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_telegram_link_codes_user ON telegram_link_codes (user_id);
