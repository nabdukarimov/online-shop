package uz.shop.bot.notify;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import uz.shop.bot.TestEvents;

class MessageFormatterTest {

    private static final long ADMIN = 111;
    private final MessageFormatter formatter = new MessageFormatter(ADMIN);

    @Test
    void newOrderGoesToAdminWithItemsTotalAndAddress() {
        OutgoingMessage m = formatter.format(TestEvents.newOrder(1)).orElseThrow();

        assertThat(m.chatId()).isEqualTo(ADMIN);
        assertThat(m.toAdmin()).isTrue();
        assertThat(m.text())
                .contains("#1024")
                .contains("iPhone 15 × 2 — 25 000 000 so'm")
                .contains("G'ilof × 1 — 300 000 so'm")
                .contains("Jami: 25 300 000 so'm")
                .contains("Ali Valiyev")
                .contains("+998901234567")
                .contains("Toshkent, Chilonzor 9-kvartal, 12-uy")
                .contains("yetkazishda");
    }

    @Test
    void statusChangeGoesToCustomerWithUzbekLabel() {
        OutgoingMessage m = formatter.format(TestEvents.statusChanged(2, "DELIVERING")).orElseThrow();

        assertThat(m.chatId()).isEqualTo(555);
        assertThat(m.toAdmin()).isFalse();
        assertThat(m.text()).contains("#1024").contains("Yangi holat: Yetkazilmoqda");
    }

    @Test
    void everyStatusHasUzbekLabel() {
        for (String status : new String[] {"NEW", "CONFIRMED", "DELIVERING", "DELIVERED", "CANCELLED"}) {
            assertThat(MessageFormatter.STATUS_LABELS).containsKey(status);
        }
        assertThat(formatter.format(TestEvents.statusChanged(3, "CANCELLED")).orElseThrow().text())
                .contains("Bekor qilindi");
    }

    @Test
    void unknownTypeOrIncompletePayloadProducesNoMessage() {
        assertThat(formatter.format(TestEvents.event(4, "SOMETHING_ELSE", "{\"orderId\": 1}"))).isEmpty();
        assertThat(formatter.format(TestEvents.event(5, "ORDER_STATUS_CHANGED",
                "{\"orderId\": 1, \"status\": \"NEW\"}"))).isEmpty();
        assertThat(formatter.format(TestEvents.event(6, "NEW_ORDER", "{}"))).isEmpty();
    }

    @Test
    void moneyIsGroupedByThousands() {
        assertThat(MessageFormatter.money(0)).isEqualTo("0 so'm");
        assertThat(MessageFormatter.money(999)).isEqualTo("999 so'm");
        assertThat(MessageFormatter.money(1000)).isEqualTo("1 000 so'm");
        assertThat(MessageFormatter.money(12500000)).isEqualTo("12 500 000 so'm");
    }

    @Test
    void veryLongOrderFitsTelegramLimit() {
        StringBuilder items = new StringBuilder();
        for (int i = 0; i < 300; i++) {
            items.append(i == 0 ? "" : ",").append("{\"name\":\"Mahsulot ").append(i)
                    .append("\",\"quantity\":1,\"unitPrice\":1000}");
        }
        var event = TestEvents.event(7, "NEW_ORDER", "{\"orderId\":1,\"customerName\":\"A\",\"phone\":\"+998\","
                + "\"address\":\"X\",\"totalAmount\":300000,\"items\":[" + items + "]}");

        assertThat(formatter.format(event).orElseThrow().text()).hasSizeLessThanOrEqualTo(4096);
    }
}
