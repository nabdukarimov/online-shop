package uz.shop.bot.telegram;

/**
 * Telegram so'rovi muvaffaqiyatsiz. {@code permanent} — qayta urinish foydasiz
 * (400/403: chat topilmadi, bot bloklangan). Qolganlari (tarmoq, 429, 5xx, 401/404 — sozlama xatosi) vaqtincha.
 */
public class TelegramException extends RuntimeException {

    private final boolean permanent;
    private final long retryAfterSeconds;

    public TelegramException(String message, boolean permanent, long retryAfterSeconds) {
        super(message);
        this.permanent = permanent;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public boolean isPermanent() {
        return permanent;
    }

    /** 429 da Telegram so'ragan kutish; aks holda 0. */
    public long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
