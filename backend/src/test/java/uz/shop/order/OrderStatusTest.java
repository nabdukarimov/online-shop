package uz.shop.order;

import org.junit.jupiter.api.Test;
import uz.shop.order.entity.OrderStatus;


import static org.assertj.core.api.Assertions.assertThat;
import static uz.shop.order.entity.OrderStatus.CANCELLED;
import static uz.shop.order.entity.OrderStatus.CONFIRMED;
import static uz.shop.order.entity.OrderStatus.DELIVERED;
import static uz.shop.order.entity.OrderStatus.DELIVERING;
import static uz.shop.order.entity.OrderStatus.NEW;

/** Ruxsat jadvali to'liq: 5x5 = 25 juftlikdan faqat 6 tasi ruxsat etilgan. */
class OrderStatusTest {

    @Test
    void onlyAllowedTransitionsPass() {
        assertThat(NEW.allowedNext()).containsExactly(CONFIRMED, CANCELLED);
        assertThat(CONFIRMED.allowedNext()).containsExactly(DELIVERING, CANCELLED);
        assertThat(DELIVERING.allowedNext()).containsExactly(DELIVERED, CANCELLED);
        assertThat(DELIVERED.allowedNext()).isEmpty();
        assertThat(CANCELLED.allowedNext()).isEmpty();

        int allowed = 0;
        for (OrderStatus from : OrderStatus.values()) {
            for (OrderStatus to : OrderStatus.values()) {
                if (from.canTransitionTo(to)) {
                    allowed++;
                }
            }
        }
        assertThat(allowed).isEqualTo(6);
        assertThat(DELIVERED.canTransitionTo(CANCELLED)).isFalse();
        assertThat(NEW.canTransitionTo(DELIVERED)).isFalse();
        assertThat(CANCELLED.canTransitionTo(NEW)).isFalse();
    }

    @Test
    void allowedNextIsACopy() {
        NEW.allowedNext().clear();
        assertThat(NEW.allowedNext()).hasSize(2);
    }
}
