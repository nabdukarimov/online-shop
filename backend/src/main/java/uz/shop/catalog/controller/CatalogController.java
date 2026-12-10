package uz.shop.catalog.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.shop.catalog.dto.CategoryResponse;
import uz.shop.catalog.dto.ProductResponse;
import uz.shop.catalog.service.CategoryService;
import uz.shop.catalog.service.ProductService;
import uz.shop.common.dto.PageParams;
import uz.shop.common.dto.PageResponse;

import java.util.List;

/** Public katalog (token kerak emas). */
@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CategoryService categoryService;
    private final ProductService productService;

    public CatalogController(CategoryService categoryService, ProductService productService) {
        this.categoryService = categoryService;
        this.productService = productService;
    }

    @GetMapping("/categories")
    public List<CategoryResponse> categories() {
        return categoryService.list();
    }

    @GetMapping("/products")
    public PageResponse<ProductResponse> products(@RequestParam(required = false) Long categoryId,
                                                  @RequestParam(required = false) String q,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return productService.listPublic(categoryId, q, PageParams.of(page, size));
    }

    @GetMapping("/products/{id}")
    public ProductResponse product(@PathVariable Long id) {
        return productService.getPublic(id);
    }
}
