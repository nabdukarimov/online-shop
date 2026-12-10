package uz.shop.catalog.dto;

import uz.shop.catalog.entity.Product;

/**
 * Admin ro'yxati uchun: public obyekt + active (o'chirilgan mahsulotni ham ko'rish va tiklash uchun)
 * + version (PUT da qaytariladi: shu orada mahsulot o'zgargan bo'lsa 409 PRODUCT_MODIFIED).
 */
public record AdminProductResponse(Long id, Long categoryId, String name, long price, String imageUrl,
                                   int stock, boolean available, boolean active, long version) {

    public static AdminProductResponse from(Product p) {
        return new AdminProductResponse(p.getId(), p.getCategory().getId(), p.getName(), p.getPrice(),
                ProductResponse.imageUrl(p), p.getStock(), p.isAvailable(), p.isActive(), p.getVersion());
    }
}
