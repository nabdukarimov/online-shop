package uz.shop.catalog.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import uz.shop.catalog.entity.Product;
import uz.shop.catalog.repository.ProductRepository;
import uz.shop.common.error.ApiException;

import java.util.Comparator;
import java.util.List;

/**
 * Ombor qoldig'i. Faqat chaqiruvchining tranzaksiyasi ichida ishlaydi (MANDATORY): buyurtma yoki bekor qilish
 * bilan bitta tranzaksiya — xato bo'lsa hammasi birga orqaga qaytadi.
 *
 * Mahsulotlar har doim id bo'yicha o'sish tartibida yangilanadi: ikki buyurtma bir xil mahsulotlarni
 * teskari tartibda qulflab, bir-birini kutib qolmasligi (deadlock) uchun.
 */
@Service
public class StockService {

    private final ProductRepository products;

    public StockService(ProductRepository products) {
        this.products = products;
    }

    /**
     * Har qator uchun atomik UPDATE ... WHERE stock >= q AND active. 0 qator bo'lsa — 409 va tranzaksiya
     * rollback bo'ladi (oldin kamaytirilgan qatorlar ham qaytadi).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void decrease(List<StockLine> lines) {
        for (StockLine line : sorted(lines)) {
            if (products.decreaseStock(line.productId(), line.quantity()) == 0) {
                throw rejection(line);
            }
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void increase(List<StockLine> lines) {
        for (StockLine line : sorted(lines)) {
            products.increaseStock(line.productId(), line.quantity());
        }
    }

    private ApiException rejection(StockLine line) {
        Product product = products.findById(line.productId()).orElse(null);
        if (product == null || !product.isActive()) {
            return new ApiException(HttpStatus.CONFLICT, "PRODUCT_UNAVAILABLE",
                    "Savatdagi mahsulot sotuvdan olingan",
                    List.of(new UnavailableProduct(line.productId())));
        }
        return new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK", "Omborda yetarli mahsulot yo'q",
                List.of(new StockShortage(line.productId(), line.quantity(), product.getStock())));
    }

    private static List<StockLine> sorted(List<StockLine> lines) {
        return lines.stream().sorted(Comparator.comparing(StockLine::productId)).toList();
    }

    public record StockLine(Long productId, int quantity) {
    }

    /** INSUFFICIENT_STOCK details elementi: { productId, requested, available }. */
    public record StockShortage(Long productId, int requested, int available) {
    }

    /** PRODUCT_UNAVAILABLE details elementi: { productId }. */
    public record UnavailableProduct(Long productId) {
    }
}
