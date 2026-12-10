package uz.shop.catalog.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.shop.catalog.dto.CategoryRequest;
import uz.shop.catalog.dto.CategoryResponse;
import uz.shop.catalog.entity.Category;
import uz.shop.catalog.repository.CategoryRepository;
import uz.shop.catalog.repository.ProductRepository;
import uz.shop.common.error.ApiException;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categories;
    private final ProductRepository products;

    public CategoryService(CategoryRepository categories, ProductRepository products) {
        this.categories = categories;
        this.products = products;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list() {
        return categories.findAllWithProductCount();
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        if (categories.existsByName(name)) {
            throw nameTaken();
        }
        Category category = saveOrConflict(new Category(name));
        return new CategoryResponse(category.getId(), category.getName(), 0);
    }

    @Transactional
    public CategoryResponse rename(Long id, CategoryRequest request) {
        Category category = categories.findById(id).orElseThrow(() -> ApiException.notFound("Kategoriya topilmadi"));
        String name = request.name().trim();
        if (categories.existsByNameAndIdNot(name, id)) {
            throw nameTaken();
        }
        category.setName(name);
        saveOrConflict(category);
        return new CategoryResponse(category.getId(), category.getName(), categories.countActiveProducts(id));
    }

    /** Mahsuloti bor (o'chirilgani ham) kategoriya o'chmaydi — 409 CATEGORY_NOT_EMPTY. */
    @Transactional
    public void delete(Long id) {
        Category category = categories.findById(id).orElseThrow(() -> ApiException.notFound("Kategoriya topilmadi"));
        if (products.existsByCategoryId(id)) {
            throw notEmpty();
        }
        try {
            categories.delete(category);
            categories.flush();
        } catch (DataIntegrityViolationException e) {
            // Tekshiruv va o'chirish orasida mahsulot qo'shilsa — FK ON DELETE RESTRICT ushlaydi.
            throw notEmpty();
        }
    }

    private Category saveOrConflict(Category category) {
        try {
            return categories.saveAndFlush(category);
        } catch (DataIntegrityViolationException e) {
            throw nameTaken();
        }
    }

    private static ApiException nameTaken() {
        return new ApiException(HttpStatus.CONFLICT, "CATEGORY_NAME_TAKEN", "Bu nomdagi kategoriya allaqachon bor");
    }

    private static ApiException notEmpty() {
        return new ApiException(HttpStatus.CONFLICT, "CATEGORY_NOT_EMPTY",
                "Kategoriyada mahsulotlar bor, uni o'chirib bo'lmaydi (nomini o'zgartirish mumkin)");
    }
}
