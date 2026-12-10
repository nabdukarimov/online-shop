package uz.shop.cart.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.shop.cart.entity.CartItem;

import java.util.Collection;
import java.util.List;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    @Query("select ci from CartItem ci join fetch ci.product where ci.userId = :userId order by ci.productId")
    List<CartItem> findWithProducts(@Param("userId") Long userId);

    /**
     * Buyurtma berishda savat qatorlarini qulflaydi (FOR UPDATE): buyurtma tugaguncha shu foydalanuvchining
     * parallel savat o'zgarishi yoki ikkinchi buyurtmasi kutib turadi — bir savatdan ikki buyurtma chiqmaydi.
     */
    @Query(value = "SELECT * FROM cart_items WHERE user_id = :userId ORDER BY product_id FOR UPDATE", nativeQuery = true)
    List<CartItem> lockByUserId(@Param("userId") Long userId);

    /** Qo'shish yoki miqdorni o'rnatish bitta atomik SQL'da (UNIQUE (user_id, product_id) bo'yicha). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            INSERT INTO cart_items (user_id, product_id, quantity) VALUES (:userId, :productId, :quantity)
            ON CONFLICT (user_id, product_id) DO UPDATE SET quantity = EXCLUDED.quantity
            """, nativeQuery = true)
    int upsert(@Param("userId") Long userId, @Param("productId") Long productId, @Param("quantity") int quantity);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM cart_items WHERE user_id = :userId AND product_id = :productId", nativeQuery = true)
    int deleteItem(@Param("userId") Long userId, @Param("productId") Long productId);

    /** Buyurtmaga kirgan qatorlarnigina o'chiradi (shu orada qo'shilgan boshqa mahsulot savatda qoladi). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM cart_items WHERE user_id = :userId AND product_id IN (:productIds)", nativeQuery = true)
    int deleteItems(@Param("userId") Long userId, @Param("productIds") Collection<Long> productIds);
}
