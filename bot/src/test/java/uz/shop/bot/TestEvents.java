package uz.shop.bot;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import uz.shop.bot.backend.BotEvent;

/** Testlar uchun hodisalar — docs/api.md, 6-bo'limdagi namunalar. */
public final class TestEvents {

    private static final ObjectMapper JSON = new ObjectMapper();

    private TestEvents() {
    }

    public static BotEvent newOrder(long id) {
        return event(id, "NEW_ORDER", """
                {"orderId": 1024, "customerName": "Ali Valiyev", "phone": "+998901234567",
                 "address": "Toshkent, Chilonzor 9-kvartal, 12-uy", "totalAmount": 25300000,
                 "items": [ {"name": "iPhone 15", "quantity": 2, "unitPrice": 12500000},
                            {"name": "G'ilof", "quantity": 1, "unitPrice": 300000} ]}""");
    }

    public static BotEvent statusChanged(long id, String status) {
        return event(id, "ORDER_STATUS_CHANGED",
                "{\"orderId\": 1024, \"status\": \"" + status + "\", \"telegramChatId\": 555}");
    }

    public static BotEvent event(long id, String type, String payloadJson) {
        try {
            return new BotEvent(id, type, Instant.parse("2026-12-10T09:30:00Z"), JSON.readTree(payloadJson));
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }
}
