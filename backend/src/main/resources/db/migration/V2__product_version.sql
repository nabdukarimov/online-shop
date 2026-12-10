-- 3-bosqich: mahsulot versiyasi (optimistik qulf).
-- Admin mahsulotni eski ma'lumot asosida tahrirlasa (masalan, shu orada buyurtma qoldiqni kamaytirgan bo'lsa),
-- PUT dagi version mos kelmaydi -> 409 PRODUCT_MODIFIED. Buyurtma va bekor qilish ham version'ni oshiradi.
ALTER TABLE products ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
