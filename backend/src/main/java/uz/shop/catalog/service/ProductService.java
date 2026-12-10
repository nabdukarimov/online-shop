package uz.shop.catalog.service;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import uz.shop.catalog.dto.AdminProductResponse;
import uz.shop.catalog.dto.ImageUploadResponse;
import uz.shop.catalog.dto.ProductRequest;
import uz.shop.catalog.dto.ProductResponse;
import uz.shop.catalog.entity.Category;
import uz.shop.catalog.entity.Product;
import uz.shop.catalog.repository.CategoryRepository;
import uz.shop.catalog.repository.ProductRepository;
import uz.shop.common.dto.PageResponse;
import uz.shop.common.error.ApiException;

@Service
public class ProductService {

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final ImageStorageService images;

    public ProductService(ProductRepository products, CategoryRepository categories, ImageStorageService images) {
        this.products = products;
        this.categories = categories;
        this.images = images;
    }

    /** Public katalog: faqat active mahsulotlar. */
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> listPublic(Long categoryId, String q, Pageable pageable) {
        return PageResponse.of(products.search(true, categoryId, toLikePattern(q), pageable), ProductResponse::from);
    }

    @Transactional(readOnly = true)
    public ProductResponse getPublic(Long id) {
        return products.findByIdAndActiveTrue(id)
                .map(ProductResponse::from)
                .orElseThrow(() -> ApiException.notFound("Mahsulot topilmadi"));
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminProductResponse> listAdmin(Long categoryId, boolean includeInactive, Pageable pageable) {
        return PageResponse.of(products.search(!includeInactive, categoryId, null, pageable), AdminProductResponse::from);
    }

    @Transactional
    public AdminProductResponse create(ProductRequest request) {
        Product product = new Product(findCategory(request.categoryId()), request.name().trim(),
                request.price(), request.stock(), activeOrDefault(request));
        return AdminProductResponse.from(products.save(product));
    }

    @Transactional
    public AdminProductResponse update(Long id, ProductRequest request) {
        Product product = findProduct(id);
        product.update(findCategory(request.categoryId()), request.name().trim(),
                request.price(), request.stock(), activeOrDefault(request));
        return AdminProductResponse.from(product);
    }

    /** Mahsulot bazadan o'chirilmaydi — eski buyurtmalar unga bog'langan; katalogdan yashiriladi. */
    @Transactional
    public void deactivate(Long id) {
        findProduct(id).deactivate();
    }

    @Transactional
    public ImageUploadResponse uploadImage(Long id, MultipartFile file) {
        Product product = findProduct(id);
        String oldImage = product.getImagePath();
        String fileName = images.store(product.getId(), file);
        product.setImagePath(fileName);
        products.flush();
        if (oldImage != null) {
            images.deleteQuietly(oldImage);
        }
        return new ImageUploadResponse("/images/" + fileName);
    }

    private Product findProduct(Long id) {
        return products.findById(id).orElseThrow(() -> ApiException.notFound("Mahsulot topilmadi"));
    }

    private Category findCategory(Long categoryId) {
        return categories.findById(categoryId)
                .orElseThrow(() -> ApiException.validation("categoryId", "Bunday kategoriya yo'q"));
    }

    private static boolean activeOrDefault(ProductRequest request) {
        return request.active() == null || request.active();
    }

    /** "iPh" -> "%iPh%". LIKE maxsus belgilari (% _ \) ekranlanadi — foydalanuvchi ularni oddiy harf sifatida qidiradi. */
    static String toLikePattern(String q) {
        if (q == null || q.isBlank()) {
            return null;
        }
        String escaped = q.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
