package uz.shop.bot.notify;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import uz.shop.bot.backend.BotEvent;
import uz.shop.bot.config.BotProperties;
import uz.shop.bot.telegram.TelegramClient;

/**
 * Backend hodisasini Telegram xabariga aylantiradi. Faqat matn — hech qayerga so'rov yubormaydi,
 * shuning uchun alohida test qilinadi.
 */
@Component
public class MessageFormatter {

    /** Holat kodlari ilovadagi nomlar bilan bir xil (docs/architecture.md, 3-bo'lim). */
    static final Map<String, String> STATUS_LABELS = Map.of(
            "NEW", "Yangi",
            "CONFIRMED", "Tasdiqlandi",
            "DELIVERING", "Yetkazilmoqda",
            "DELIVERED", "Yetkazildi",
            "CANCELLED", "Bekor qilindi");

    private final long adminChatId;

    @Autowired
    public MessageFormatter(BotProperties props) {
        this(props.adminChatIdValue());
    }

    /** Testlar uchun. */
    MessageFormatter(long adminChatId) {
        this.adminChatId = adminChatId;
    }

    /** Bo'sh natija — hodisa turi noma'lum yoki payload to'liq emas (yuboriladigan narsa yo'q). */
    public Optional<OutgoingMessage> format(BotEvent event) {
        JsonNode p = event.payload();
        if (p == null || !p.hasNonNull("orderId")) {
            return Optional.empty();
        }
        return switch (event.type()) {
            case "NEW_ORDER" -> Optional.of(new OutgoingMessage(adminChatId, newOrder(p), true));
            case "ORDER_STATUS_CHANGED" -> p.hasNonNull("telegramChatId") && p.hasNonNull("status")
                    ? Optional.of(new OutgoingMessage(p.get("telegramChatId").asLong(), statusChanged(p), false))
                    : Optional.empty();
            default -> Optional.empty();
        };
    }

    /** US-4.7: mahsulotlar, summa, manzil (+ ism va telefon — admin xaridor bilan bog'lanishi uchun). */
    String newOrder(JsonNode p) {
        StringBuilder sb = new StringBuilder();
        sb.append("🆕 Yangi buyurtma #").append(p.path("orderId").asLong()).append("\n\n");
        sb.append("Mahsulotlar:\n");
        for (JsonNode item : p.path("items")) {
            long qty = item.path("quantity").asLong();
            long price = item.path("unitPrice").asLong();
            sb.append("• ").append(item.path("name").asText())
                    .append(" × ").append(qty)
                    .append(" — ").append(money(price * qty)).append('\n');
        }
        sb.append("\nJami: ").append(money(p.path("totalAmount").asLong())).append('\n');
        sb.append("To'lov: yetkazishda\n\n");
        sb.append("Xaridor: ").append(p.path("customerName").asText()).append('\n');
        sb.append("Telefon: ").append(p.path("phone").asText()).append('\n');
        sb.append("Manzil: ").append(p.path("address").asText());
        return fit(sb.toString());
    }

    /** US-4.6: buyurtma raqami va yangi holati. */
    String statusChanged(JsonNode p) {
        String code = p.path("status").asText();
        return "📦 Buyurtma #" + p.path("orderId").asLong() + "\n"
                + "Yangi holat: " + STATUS_LABELS.getOrDefault(code, code);
    }

    /** 25000000 → "25 000 000 so'm". Pul backend'da butun so'mda (bigint) saqlanadi. */
    static String money(long amount) {
        String digits = Long.toString(Math.abs(amount));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) {
                sb.append(' ');
            }
            sb.append(digits.charAt(i));
        }
        return (amount < 0 ? "-" : "") + sb + " so'm";
    }

    /** Juda ko'p mahsulotli buyurtma Telegram chegarasidan oshmasin. */
    private static String fit(String text) {
        int max = TelegramClient.MAX_TEXT_LENGTH;
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }
}
