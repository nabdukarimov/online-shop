package uz.shop.bot.telegram;

/**
 * Telegram'ga so'rov bajarilmadi. Xabarda token BO'LMAYDI (token URL ichida, shuning uchun asl istisno
 * va uning matni bu yerga ulanmaydi).
 *
 * <p>{@code permanent = true} — qayta urinish foyda bermaydi: chat topilmadi (400) yoki foydalanuvchi
 * botni bloklagan (403). {@code false} — vaqtinchalik: tarmoq, 429, 5xx.
 */
public class TelegramException extends RuntimeException {

    private final boolean permanent;

    public TelegramException(String message, boolean permanent) {
        super(message);
        this.permanent = permanent;
    }

    public boolean isPermanent() {
        return permanent;
    }
}
