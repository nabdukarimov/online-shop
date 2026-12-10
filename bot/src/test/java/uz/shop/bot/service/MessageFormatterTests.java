package uz.shop.bot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MessageFormatterTests {

    private static JsonNode json(String s) throws Exception {
        return new ObjectMapper().readTree(s);
    }

    @Test
    void moneyUsesSpaceGrouping() {
        assertThat(MessageFormatter.money(25_000_000)).isEqualTo("25 000 000 so'm");
        assertThat(MessageFormatter.money(0)).isEqualTo("0 so'm");
        assertThat(MessageFormatter.money(999)).isEqualTo("999 so'm");
    }

    @Test
    void newOrderContainsEverythingRequiredByUs47() throws Exception {
        String text = MessageFormatter.newOrder(json("""
                {"orderId":1024,"customerName":"Ali Valiyev","phone":"+998901234567",
                 "address":"Toshkent, Chilonzor 9-kvartal, 12-uy","totalAmount":25000000,
                 "items":[{"name":"iPhone 15","quantity":2,"unitPrice":12500000}]}"""));
        assertThat(text).isEqualTo("""
                Yangi buyurtma #1024

                Mahsulotlar:
                1. iPhone 15 × 2 — 12 500 000 so'm

                Jami: 25 000 000 so'm

                Ism: Ali Valiyev
                Telefon: +998901234567
                Manzil: Toshkent, Chilonzor 9-kvartal, 12-uy
                To'lov: yetkazishda""");
    }

    @Test
    void newOrderIsTruncatedToTelegramLimit() throws Exception {
        StringBuilder items = new StringBuilder();
        for (int i = 0; i < 300; i++) {
            items.append(i > 0 ? "," : "").append("{\"name\":\"Mahsulot nomi uzun ").append(i)
                    .append("\",\"quantity\":1,\"unitPrice\":1000}");
        }
        String text = MessageFormatter.newOrder(json("{\"orderId\":1,\"customerName\":\"Ali\",\"phone\":\"+998901234567\","
                + "\"address\":\"Manzil uzun\",\"totalAmount\":1,\"items\":[" + items + "]}"));
        assertThat(text.length()).isLessThanOrEqualTo(4096);
    }

    @Test
    void statusIsInUzbek() throws Exception {
        assertThat(MessageFormatter.statusChanged(json("{\"orderId\":7,\"status\":\"CONFIRMED\"}")))
                .isEqualTo("Buyurtma #7\nYangi holat: Tasdiqlandi");
        assertThat(MessageFormatter.statusUz("NEW")).isEqualTo("Yangi");
        assertThat(MessageFormatter.statusUz("DELIVERING")).isEqualTo("Yetkazilmoqda");
        assertThat(MessageFormatter.statusUz("DELIVERED")).isEqualTo("Yetkazildi");
        assertThat(MessageFormatter.statusUz("CANCELLED")).isEqualTo("Bekor qilindi");
    }

    @Test
    void missingFieldIsRejected() throws Exception {
        assertThatThrownBy(() -> MessageFormatter.statusChanged(json("{\"orderId\":7}")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
