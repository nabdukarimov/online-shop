package uz.shop.auth;

import org.junit.jupiter.api.Test;
import uz.shop.auth.service.TelegramLinkAttemptLimiter;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** Telegram kod limiti: 5 urinish -> 15 daqiqa blok, blok tugagach yana 5 urinish. */
class TelegramLinkAttemptLimiterTest {

    /** Testda vaqtni qo'lda surish uchun soat. */
    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-10T10:00:00Z");

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void lockLastsFifteenMinutesThenAttemptsAreAllowedAgain() {
        MutableClock clock = new MutableClock();
        TelegramLinkAttemptLimiter limiter = new TelegramLinkAttemptLimiter(clock);

        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire(1L)).isZero();
        }
        assertThat(limiter.tryAcquire(1L)).isEqualTo(15 * 60);
        assertThat(limiter.tryAcquire(2L)).isZero();

        clock.advance(Duration.ofMinutes(14));
        assertThat(limiter.tryAcquire(1L)).isEqualTo(60);

        clock.advance(Duration.ofMinutes(1));
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire(1L)).isZero();
        }
        assertThat(limiter.tryAcquire(1L)).isPositive();
    }

    @Test
    void resetClearsLock() {
        TelegramLinkAttemptLimiter limiter = new TelegramLinkAttemptLimiter(new MutableClock());
        for (int i = 0; i < 6; i++) {
            limiter.tryAcquire(1L);
        }
        limiter.reset(1L);
        assertThat(limiter.tryAcquire(1L)).isZero();
    }
}
