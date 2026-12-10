package uz.shop.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.shop.auth.dto.AuthResponse;
import uz.shop.auth.dto.LoginRequest;
import uz.shop.auth.dto.RegisterRequest;
import uz.shop.auth.dto.UserResponse;
import uz.shop.auth.entity.Role;
import uz.shop.auth.entity.User;
import uz.shop.auth.repository.UserRepository;
import uz.shop.common.error.ApiException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;
    private final int maxFailedLogins;
    private final Duration lockDuration;
    /** Mavjud bo'lmagan telefon uchun ham BCrypt ishlaydi — javob vaqtidan telefon borligini bilib bo'lmaydi. */
    private final String dummyHash;

    public AuthService(UserRepository users,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       Clock clock,
                       @Value("${app.security.max-failed-logins:5}") int maxFailedLogins,
                       @Value("${app.security.lock-duration:PT15M}") Duration lockDuration) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
        this.maxFailedLogins = maxFailedLogins;
        this.lockDuration = lockDuration;
        this.dummyHash = passwordEncoder.encode("timing-equalizer");
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (users.existsByPhone(request.phone())) {
            throw phoneTaken();
        }
        User user = new User(request.fullName().trim(), request.phone(),
                passwordEncoder.encode(request.password()), Role.CUSTOMER);
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Ikki parallel ro'yxatdan o'tish: UNIQUE (phone) ikkinchisini to'xtatadi.
            throw phoneTaken();
        }
        return toAuthResponse(user);
    }

    /**
     * Ataylab @Transactional emas: noto'g'ri parol hisobi (registerFailedLogin) o'z tranzaksiyasida
     * saqlanadi va 401 xatosi uni orqaga qaytarmaydi.
     */
    public AuthResponse login(LoginRequest request) {
        User user = users.findByPhone(request.phone()).orElse(null);
        if (user == null) {
            passwordEncoder.matches(request.password(), dummyHash);
            throw invalidCredentials();
        }

        Instant now = clock.instant();
        if (user.isLockedAt(now)) {
            // Blok paytida to'g'ri parol ham qabul qilinmaydi.
            throw locked(user.getLockedUntil(), now);
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            users.registerFailedLogin(user.getId(), maxFailedLogins, now.plus(lockDuration));
            throw invalidCredentials();
        }

        if (user.getFailedLoginCount() > 0 || user.getLockedUntil() != null) {
            users.resetFailedLogins(user.getId());
        }
        return toAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return users.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Foydalanuvchi topilmadi"));
    }

    private AuthResponse toAuthResponse(User user) {
        JwtService.IssuedToken token = jwtService.issue(user);
        return new AuthResponse(token.token(), token.expiresAt(), UserResponse.from(user));
    }

    private static ApiException phoneTaken() {
        return new ApiException(HttpStatus.CONFLICT, "PHONE_TAKEN", "Bu telefon raqami allaqachon ro'yxatdan o'tgan");
    }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Telefon yoki parol noto'g'ri");
    }

    private static ApiException locked(Instant lockedUntil, Instant now) {
        long seconds = Math.max(1, Duration.between(now, lockedUntil).toSeconds());
        return new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
                "Ko'p marta noto'g'ri parol kiritildi. Akkaunt vaqtincha bloklangan",
                Map.of("retryAfterSeconds", seconds));
    }
}
