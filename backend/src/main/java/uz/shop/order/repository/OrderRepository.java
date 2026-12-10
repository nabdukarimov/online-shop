package uz.shop.order.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.shop.order.entity.Order;
import uz.shop.order.entity.OrderStatus;

import java.time.Instant;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    /** IDOR'dan himoya: buyurtma faqat egasi bilan birga qidiriladi — boshqaniki "topilmadi" bo'ladi. */
    @Query("select o from ShopOrder o left join fetch o.items where o.id = :id and o.user.id = :userId")
    Optional<Order> findOwned(@Param("id") Long id, @Param("userId") Long userId);

    @Query("select o from ShopOrder o join fetch o.user left join fetch o.items where o.id = :id")
    Optional<Order> findWithDetails(@Param("id") Long id);

    Page<Order> findByUserId(Long userId, Pageable pageable);

    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    /**
     * Atomik holat o'tishi: faqat holat hali :from bo'lsa yangilanadi. Ikki parallel so'rovdan biri
     * qatorni qulflaydi, ikkinchisi kutadi va keyin "status = :from" sharti bajarilmaydi -> 0 qator -> 409.
     * Shu sabab ikki parallel bekor qilish qoldiqni ikki marta qaytara olmaydi.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ShopOrder o set o.status = :to, o.updatedAt = :now where o.id = :id and o.status = :from")
    int changeStatus(@Param("id") Long id, @Param("from") OrderStatus from, @Param("to") OrderStatus to,
                     @Param("now") Instant now);

    @Query("select o.status from ShopOrder o where o.id = :id")
    Optional<OrderStatus> findStatus(@Param("id") Long id);
}
