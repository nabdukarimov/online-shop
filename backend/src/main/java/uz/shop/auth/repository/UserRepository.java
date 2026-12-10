package uz.shop.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import uz.shop.auth.entity.Role;
import uz.shop.auth.entity.User;

import java.time.Instant;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByPhone(String phone);

    boolean existsByPhone(String phone);

    boolean existsByRole(Role role);

    /**
     * Noto'g'ri parolni atomik hisoblash (parallel so'rovlarda ham hisob yo'qolmaydi).
     * PostgreSQL SET ichida eski qatordagi qiymatni ko'radi, shuning uchun ikkala CASE bir xil sonni tekshiradi:
     * limitga yetsa — blok qo'yiladi va hisoblagich nolga tushadi (blok tugagach yana 5 ta urinish).
     * O'z tranzaksiyasida ishlaydi: login 401 bilan tugasa ham hisob saqlanib qoladi.
     */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query(value = """
            UPDATE users SET
                failed_login_count = CASE WHEN failed_login_count + 1 >= :maxAttempts THEN 0
                                          ELSE failed_login_count + 1 END,
                locked_until       = CASE WHEN failed_login_count + 1 >= :maxAttempts THEN :lockUntil
                                          ELSE locked_until END
            WHERE id = :id
            """, nativeQuery = true)
    int registerFailedLogin(@Param("id") Long id,
                            @Param("maxAttempts") int maxAttempts,
                            @Param("lockUntil") Instant lockUntil);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query(value = "UPDATE users SET failed_login_count = 0, locked_until = NULL WHERE id = :id", nativeQuery = true)
    int resetFailedLogins(@Param("id") Long id);

    /**
     * Bitta Telegram chat — bitta akkaunt (UNIQUE telegram_chat_id). Chat boshqa akkauntga bog'langan bo'lsa,
     * eski bog'lanish olib tashlanadi: oxirgi bog'langan akkaunt xabar oladi.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE users SET telegram_chat_id = NULL WHERE telegram_chat_id = :chatId AND id <> :userId",
            nativeQuery = true)
    int unlinkChatFromOthers(@Param("chatId") Long chatId, @Param("userId") Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE users SET telegram_chat_id = :chatId WHERE id = :userId", nativeQuery = true)
    int linkChat(@Param("userId") Long userId, @Param("chatId") Long chatId);
}
