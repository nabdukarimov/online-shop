package uz.shop.catalog.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.shop.catalog.entity.Product;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    String SEARCH_WHERE = """
            WHERE (p.active OR NOT CAST(:activeOnly AS boolean))
              AND (CAST(:categoryId AS bigint) IS NULL OR p.category_id = CAST(:categoryId AS bigint))
              AND (CAST(:pattern AS text) IS NULL OR p.name ILIKE CAST(:pattern AS text))
            """;

    /**
     * Katalog qidiruvi. Native SQL ataylab: "name ILIKE '%so'z%'" — katta-kichik harf farqsiz, qism so'z ham;
     * products(name gin_trgm_ops) indeksi aynan ILIKE'ni tezlashtiradi (JPQL lower(..) LIKE indeksni ishlatmaydi).
     * Tartib: avval mavjudlari (stock > 0), keyin nom bo'yicha.
     */
    @Query(value = "SELECT p.* FROM products p " + SEARCH_WHERE
            + " ORDER BY (p.stock > 0) DESC, lower(p.name), p.id",
            countQuery = "SELECT count(*) FROM products p " + SEARCH_WHERE,
            nativeQuery = true)
    Page<Product> search(@Param("activeOnly") boolean activeOnly,
                         @Param("categoryId") Long categoryId,
                         @Param("pattern") String pattern,
                         Pageable pageable);

    Optional<Product> findByIdAndActiveTrue(Long id);

    /** Kategoriyada birorta mahsulot (o'chirilgani ham) bormi — FK ON DELETE RESTRICT bilan mos. */
    boolean existsByCategoryId(Long categoryId);

    /**
     * Qoldiqni atomik kamaytirish (buyurtma). Shart WHERE ichida: tekshirish va yozish bitta SQL —
     * PostgreSQL qatorni qulflaydi, parallel ikkinchi so'rov birinchisi tugashini kutadi va yangilangan
     * qoldiqni qayta tekshiradi. Qoldiq yetmasa yoki mahsulot o'chirilgan bo'lsa — 0 qator.
     * version ham oshadi: admin eski qoldiqni ustidan yozib yubormasin.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE products SET stock = stock - :quantity, version = version + 1, updated_at = now()
            WHERE id = :id AND stock >= :quantity AND active
            """, nativeQuery = true)
    int decreaseStock(@Param("id") Long id, @Param("quantity") int quantity);

    /** Bekor qilinganda qoldiqni qaytarish (o'chirilgan mahsulotga ham — ombordagi narsa baribir qaytadi). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE products SET stock = stock + :quantity, version = version + 1, updated_at = now()
            WHERE id = :id
            """, nativeQuery = true)
    int increaseStock(@Param("id") Long id, @Param("quantity") int quantity);
}
