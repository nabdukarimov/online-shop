package uz.shop.auth.service;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Telegram bog'lash kodini taxmin qilishdan himoya: bitta chat (telegramChatId) uchun 5 ta noto'g'ri kod —
 * 15 daqiqa blok. Blok paytida to'g'ri kod ham qabul qilinmaydi.
 *
 * In-memory (LoginRateLimiter kabi): bitta backend nusxasi uchun yetarli, migratsiya kerak emas.
 * Qayta ishga tushganda hisob yo'qolishi xavfli emas — kod baribir 10 daqiqada eskiradi.
 *
 * Har urinish kod tekshirilishidan OLDIN hisoblanadi (compute() bitta kalit uchun atomik):
 * bir chatdan parallel yuborilgan so'rovlar ham limitdan oshib keta olmaydi. Muvaffaqiyatda hisob nollanadi.
 */
@Component
public class TelegramLinkAttemptLimiter {

    static final int MAX_ATTEMPTS = 5;
    static final Duration LOCK = Duration.ofMinutes(15);
    private static final int CLEANUP_THRESHOLD = 10_000;

    private final Map<Long, State> states = new ConcurrentHashMap<>();
    private final Clock clock;

    public TelegramLinkAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    /**
     * Urinishni ro'yxatga oladi.
     * @return 0 — ruxsat; aks holda chat bloklangan va necha soniyadan keyin qayta urinish mumkin.
     */
    public long tryAcquire(long chatId) {
        long now = clock.millis();
        if (states.size() > CLEANUP_THRESHOLD) {
            states.values().removeIf(s -> s.isStale(now));
        }
        long[] retryAfter = {0};
        states.compute(chatId, (key, s) -> {
            if (s == null || s.isStale(now)) {
                s = new State(0, 0, now);
            }
            if (s.lockedUntil > now) {
                retryAfter[0] = Math.max(1, (s.lockedUntil - now + 999) / 1000);
                return s;
            }
            int attempts = s.attempts + 1;
            // 5-urinish hali tekshiriladi; u ham noto'g'ri bo'lsa, keyingi so'rovlar blokka tushadi.
            long lockedUntil = attempts >= MAX_ATTEMPTS ? now + LOCK.toMillis() : 0;
            return new State(attempts, lockedUntil, now);
        });
        return retryAfter[0];
    }

    /** To'g'ri kod bilan bog'landi — hisob va blok olib tashlanadi. */
    public void reset(long chatId) {
        states.remove(chatId);
    }

    /** Testlar uchun: barcha hisoblagichlarni tozalash. */
    public void resetAll() {
        states.clear();
    }

    /**
     * @param lastAttempt oxirgi urinish vaqti: blok yo'q va 15 daqiqa urinish bo'lmagan bo'lsa, hisob eskirgan.
     */
    private record State(int attempts, long lockedUntil, long lastAttempt) {
        boolean isStale(long now) {
            return lockedUntil <= now && now - lastAttempt >= LOCK.toMillis();
        }
    }
}
