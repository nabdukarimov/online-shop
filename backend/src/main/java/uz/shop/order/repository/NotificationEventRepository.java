package uz.shop.order.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.shop.order.entity.NotificationEvent;

import java.time.Instant;
import java.util.List;

public interface NotificationEventRepository extends JpaRepository<NotificationEvent, Long> {

    /** Yetkazilmaganlar, id o'sish tartibida (ix_notification_events_pending indeksi). */
    @Query(value = "SELECT * FROM notification_events WHERE delivered_at IS NULL ORDER BY id LIMIT :limit",
            nativeQuery = true)
    List<NotificationEvent> findPending(@Param("limit") int limit);

    /** Takroriy ack xato emas — birinchi delivered_at saqlanib qoladi. 0 qator — bunday hodisa yo'q. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update NotificationEvent e set e.deliveredAt = coalesce(e.deliveredAt, :now) where e.id = :id")
    int markDelivered(@Param("id") Long id, @Param("now") Instant now);
}
