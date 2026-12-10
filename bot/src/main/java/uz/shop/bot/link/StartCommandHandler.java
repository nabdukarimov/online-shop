package uz.shop.bot.link;

import org.springframework.stereotype.Component;
import uz.shop.bot.backend.BackendClient;
import uz.shop.bot.backend.BackendException;
import uz.shop.bot.backend.LinkResult;

/**
 * Foydalanuvchi botga yozgan matnga javob. Asosiysi — {@code /start KOD}: ilovadagi «Telegram'ni bog'lash»
 * tugmasi {@code https://t.me/<bot>?start=KOD} havolasini ochadi, Telegram esa botga «/start KOD» yuboradi.
 * Kod backend'da tekshiriladi; bot o'zi hech narsani saqlamaydi.
 */
@Component
public class StartCommandHandler {

    static final String HELP = """
            Salom! Bu do'kon boti buyurtmangiz holati o'zgarganda xabar yuboradi.

            Ulash uchun: ilovada Profil → «Telegram'ni bog'lash» tugmasini bosing.""";
    static final String INVALID_CODE = "❌ Kod noto'g'ri yoki muddati o'tgan. Ilovada yangi kod oling.";
    static final String UNAVAILABLE = "⚠️ Xizmat hozir ishlamayapti. Birozdan keyin qayta urinib ko'ring.";
    static final String PRIVATE_ONLY = "Akkauntni faqat bot bilan shaxsiy suhbatda bog'lash mumkin.";

    private final BackendClient backend;

    public StartCommandHandler(BackendClient backend) {
        this.backend = backend;
    }

    /** @return javob matni; {@code null} — javob berilmaydi. */
    public String handle(long chatId, String chatType, String text) {
        if (text == null) {
            return null;
        }
        String[] parts = text.trim().split("\\s+", 2);
        if (!parts[0].equals("/start") || parts.length < 2) {
            // Guruhlarda har bir xabarga javob bermaymiz — faqat shaxsiy suhbatda yordam matni.
            return "private".equals(chatType) ? HELP : null;
        }
        if (!"private".equals(chatType)) {
            // Guruhga bog'lansa, xaridorning buyurtma xabarlarini butun guruh ko'rib qoladi.
            return PRIVATE_ONLY;
        }
        try {
            LinkResult result = backend.linkTelegram(parts[1].trim(), chatId);
            return switch (result) {
                case LinkResult.Linked linked -> "✅ Akkaunt bog'landi" + name(linked.fullName())
                        + "!\nEndi buyurtmangiz holati o'zgarganda shu yerga xabar keladi.";
                case LinkResult.InvalidCode ignored -> INVALID_CODE;
                case LinkResult.TooManyAttempts tooMany -> "⏳ Juda ko'p noto'g'ri urinish. "
                        + minutes(tooMany.retryAfterSeconds()) + " daqiqadan keyin qayta urinib ko'ring.";
            };
        } catch (BackendException e) {
            return UNAVAILABLE;
        }
    }

    private static String name(String fullName) {
        return fullName == null || fullName.isBlank() ? "" : ", " + fullName;
    }

    private static long minutes(long seconds) {
        return Math.max(1, (seconds + 59) / 60);
    }
}
