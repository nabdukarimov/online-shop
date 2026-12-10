package uz.shop.bot.service;

import com.fasterxml.jackson.databind.JsonNode;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Xabar matnlari (oddiy matn, parse_mode yo'q — foydalanuvchi kiritgan matn xavfsiz). */
public final class MessageFormatter {

    static final int TELEGRAM_LIMIT = 4096;

    private MessageFormatter() {
    }

    /** 25000000 -> "25 000 000 so'm". */
    public static String money(long amount) {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(Locale.ROOT);
        sym.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0", sym).format(amount) + " so'm";
    }

    public static String statusUz(String status) {
        return switch (status) {
            case "NEW" -> "Yangi";
            case "CONFIRMED" -> "Tasdiqlandi";
            case "DELIVERING" -> "Yetkazilmoqda";
            case "DELIVERED" -> "Yetkazildi";
            case "CANCELLED" -> "Bekor qilindi";
            default -> status;
        };
    }

    /** US-4.7. Maydon yetishmasa {@link IllegalArgumentException} (buzuq hodisa). */
    public static String newOrder(JsonNode p) {
        StringBuilder sb = new StringBuilder();
        sb.append("Yangi buyurtma #").append(req(p, "orderId").asLong()).append("\n\nMahsulotlar:\n");
        JsonNode items = req(p, "items");
        int i = 1;
        for (JsonNode it : items) {
            sb.append(i++).append(". ").append(req(it, "name").asText())
                    .append(" × ").append(req(it, "quantity").asLong())
                    .append(" — ").append(money(req(it, "unitPrice").asLong())).append("\n");
        }
        sb.append("\nJami: ").append(money(req(p, "totalAmount").asLong()))
                .append("\n\nIsm: ").append(req(p, "customerName").asText())
                .append("\nTelefon: ").append(req(p, "phone").asText())
                .append("\nManzil: ").append(req(p, "address").asText())
                .append("\nTo'lov: yetkazishda");
        return truncate(sb.toString());
    }

    /** US-4.6. */
    public static String statusChanged(JsonNode p) {
        return "Buyurtma #" + req(p, "orderId").asLong() + "\nYangi holat: "
                + statusUz(req(p, "status").asText());
    }

    static String truncate(String s) {
        return s.length() <= TELEGRAM_LIMIT ? s : s.substring(0, TELEGRAM_LIMIT - 1) + "…";
    }

    private static JsonNode req(JsonNode node, String field) {
        JsonNode v = node == null ? null : node.get(field);
        if (v == null || v.isNull()) {
            throw new IllegalArgumentException("payload'da '" + field + "' yo'q");
        }
        return v;
    }
}
