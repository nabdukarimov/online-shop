package uz.shop.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.shop.catalog.dto.CategoryResponse;
import uz.shop.catalog.entity.Category;

import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, Long id);

    /** productCount — faqat katalogda ko'rinadigan (active) mahsulotlar. */
    @Query("""
            select new uz.shop.catalog.dto.CategoryResponse(c.id, c.name, count(p.id))
            from Category c left join Product p on p.category = c and p.active = true
            group by c.id, c.name
            order by c.name
            """)
    List<CategoryResponse> findAllWithProductCount();

    @Query("select count(p) from Product p where p.category.id = :categoryId and p.active = true")
    long countActiveProducts(@Param("categoryId") Long categoryId);
}
