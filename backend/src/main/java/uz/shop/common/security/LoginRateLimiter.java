package uz.shop.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IP bo'yicha login so'rovlari limiti: 1 daqiqalik oynada N ta so'rov (default 10).
 * Oddiy in-memory "fixed window" hisoblagich — bitta backend nusxasi uchun yetarli.
 * Akkaunt bloki (5 ta noto'g'ri parol) esa bazada saqlanadi — bu ikkinchi, tashqi himoya qatlami
 * (bitta IP'dan ko'p telefonlarni terib ko'rishni sekinlatadi).
 */
@Component
public class LoginRateLimiter {

    private static final long WINDOW_MILLIS = 60_000;
    private static final int CLEANUP_THRESHOLD = 10_000;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final int limit;
    private final Clock clock;

    public LoginRateLimiter(@Value("${app.security.login-requests-per-minute:10}") int limit, Clock clock) {
        this.limit = limit;
        this.clock = clock;
    }

    /** @return 0 — ruxsat; aks holda necha soniyadan keyin qayta urinish mumkin. */
    public long tryAcquire(String ip) {
        long now = clock.millis();
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(w -> now - w.start >= WINDOW_MILLIS);
        }
        // compute() bitta kalit uchun atomik — parallel so'rovlarda hisob yo'qolmaydi.
        Window window = windows.compute(ip, (key, w) ->
                (w == null || now - w.start >= WINDOW_MILLIS) ? new Window(now, 1) : new Window(w.start, w.count + 1));
        if (window.count <= limit) {
            return 0;
        }
        return Math.max(1, (window.start + WINDOW_MILLIS - now + 999) / 1000);
    }

    /** Testlar uchun: hisoblagichlarni tozalash. */
    public void reset() {
        windows.clear();
    }

    private record Window(long start, int count) {
    }
}
