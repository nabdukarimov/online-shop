package uz.shop.catalog.dto;

import uz.shop.catalog.entity.Product;

/** Public katalog obyekti. available=false — ilovada «Mavjud emas» (US-4.1). */
public record ProductResponse(Long id, Long categoryId, String name, long price, String imageUrl,
                              int stock, boolean available) {

    public static ProductResponse from(Product p) {
        return new ProductResponse(p.getId(), p.getCategory().getId(), p.getName(), p.getPrice(),
                imageUrl(p), p.getStock(), p.isAvailable());
    }

    public static String imageUrl(Product p) {
        return p.getImagePath() == null ? null : "/images/" + p.getImagePath();
    }
}
