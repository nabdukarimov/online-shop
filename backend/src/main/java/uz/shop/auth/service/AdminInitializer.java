package uz.shop.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uz.shop.auth.entity.Role;
import uz.shop.auth.entity.User;
import uz.shop.auth.repository.UserRepository;

/**
 * Birinchi ishga tushishda admin yaratadi: ADMIN_PHONE va ADMIN_PASSWORD berilgan bo'lsa
 * va bazada hali birorta ADMIN bo'lmasa. Admin bor bo'lsa hech narsa qilmaydi (parol qayta yozilmaydi).
 */
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String adminPhone;
    private final String adminPassword;

    public AdminInitializer(UserRepository users,
                            PasswordEncoder passwordEncoder,
                            @Value("${app.admin.phone:}") String adminPhone,
                            @Value("${app.admin.password:}") String adminPassword) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.adminPhone = adminPhone;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminPhone.isBlank() || adminPassword.isBlank()) {
            log.info("ADMIN_PHONE/ADMIN_PASSWORD berilmagan — admin avtomatik yaratilmaydi");
            return;
        }
        if (users.existsByRole(Role.ADMIN)) {
            return;
        }
        if (!adminPhone.matches("^\\+998\\d{9}$")) {
            throw new IllegalStateException("ADMIN_PHONE +998XXXXXXXXX formatida bo'lishi kerak");
        }
        if (adminPassword.length() < 8 || adminPassword.length() > 64) {
            throw new IllegalStateException("ADMIN_PASSWORD 8-64 belgi bo'lishi kerak");
        }
        if (users.existsByPhone(adminPhone)) {
            throw new IllegalStateException("ADMIN_PHONE raqami bilan xaridor allaqachon ro'yxatdan o'tgan");
        }
        users.save(new User("Administrator", adminPhone, passwordEncoder.encode(adminPassword), Role.ADMIN));
        log.info("Admin akkaunti yaratildi");
    }
}
