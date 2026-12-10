package uz.shop.auth.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.shop.auth.entity.TelegramLinkCode;

import java.time.Instant;
import java.util.Optional;

public interface TelegramLinkCodeRepository extends JpaRepository<TelegramLinkCode, String> {

    /** FOR UPDATE: bitta kod bilan ikki parallel bog'lash bo'lsa, ikkinchisi kutadi va kodni o'chirilgan holda topadi. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from TelegramLinkCode c where c.code = :code")
    Optional<TelegramLinkCode> findForUpdate(@Param("code") String code);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TelegramLinkCode c where c.userId = :userId or c.expiresAt <= :now")
    int deleteByUserIdOrExpired(@Param("userId") Long userId, @Param("now") Instant now);
}
