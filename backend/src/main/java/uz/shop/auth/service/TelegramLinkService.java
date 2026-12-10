package uz.shop.auth.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.shop.auth.dto.BotLinkResponse;
import uz.shop.auth.dto.TelegramLinkResponse;
import uz.shop.auth.entity.TelegramLinkCode;
import uz.shop.auth.entity.User;
import uz.shop.auth.repository.TelegramLinkCodeRepository;
import uz.shop.auth.repository.UserRepository;
import uz.shop.common.error.ApiException;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * Telegram'ni akkauntga bog'lash (US-4.6):
 * ilova kod so'raydi -> deepLink orqali Telegram'da /start KOD -> bot kod va chatId'ni backend'ga yuboradi.
 * Kod bir martalik, 10 daqiqa amal qiladi; yangi kod so'ralsa eskisi o'chadi.
 */
@Service
public class TelegramLinkService {

    /** Chalkash belgilar yo'q (0/O, 1/I/L) — kodni qo'lda terish ham oson. */
    static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static final int CODE_LENGTH = 6;
    private static final Duration TTL = Duration.ofMinutes(10);
    private static final int MAX_ATTEMPTS = 5;

    private final TelegramLinkCodeRepository codes;
    private final UserRepository users;
    private final TelegramLinkAttemptLimiter attemptLimiter;
    private final Clock clock;
    private final String botUsername;
    private final SecureRandom random = new SecureRandom();

    public TelegramLinkService(TelegramLinkCodeRepository codes, UserRepository users,
                               TelegramLinkAttemptLimiter attemptLimiter, Clock clock,
                               @Value("${app.bot.username:}") String botUsername) {
        this.codes = codes;
        this.users = users;
        this.attemptLimiter = attemptLimiter;
        this.clock = clock;
        this.botUsername = botUsername == null ? "" : botUsername.trim().replaceFirst("^@", "");
    }

    @Transactional
    public TelegramLinkResponse createCode(Long userId) {
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        // Foydalanuvchining eski kodi va (yo'l-yo'lakay) hamma muddati o'tgan kodlar o'chadi.
        codes.deleteByUserIdOrExpired(userId, now);
        String code = uniqueCode();
        Instant expiresAt = now.plus(TTL);
        codes.saveAndFlush(new TelegramLinkCode(code, userId, expiresAt));
        String deepLink = botUsername.isEmpty() ? null : "https://t.me/" + botUsername + "?start=" + code;
        return new TelegramLinkResponse(code, deepLink, expiresAt);
    }

    /**
     * Bot chaqiradi. Kod yo'q yoki muddati o'tgan — 404. Muvaffaqiyatli bo'lsa kod o'chadi (bir martalik).
     * Shu chatdan 5 ta noto'g'ri kod — 15 daqiqa 429 (blok paytida to'g'ri kod ham qabul qilinmaydi).
     */
    @Transactional
    public BotLinkResponse link(String rawCode, Long chatId) {
        long retryAfter = attemptLimiter.tryAcquire(chatId);
        if (retryAfter > 0) {
            throw ApiException.tooManyRequests(
                    "Juda ko'p noto'g'ri kod kiritildi. Birozdan keyin qayta urinib ko'ring", retryAfter);
        }
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        TelegramLinkCode linkCode = codes.findForUpdate(code)
                .filter(c -> !c.isExpiredAt(clock.instant()))
                .orElseThrow(() -> ApiException.notFound("Kod topilmadi yoki muddati o'tgan"));
        Long userId = linkCode.getUserId();
        codes.delete(linkCode);
        codes.flush();
        users.unlinkChatFromOthers(chatId, userId);
        users.linkChat(userId, chatId);
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("Foydalanuvchi topilmadi"));
        attemptLimiter.reset(chatId);
        return new BotLinkResponse(user.getFullName());
    }

    private String uniqueCode() {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String code = randomCode();
            if (!codes.existsById(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Unikal Telegram kodi yaratib bo'lmadi");
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
