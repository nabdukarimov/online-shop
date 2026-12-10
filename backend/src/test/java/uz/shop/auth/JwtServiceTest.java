package uz.shop.auth;

import org.junit.jupiter.api.Test;
import uz.shop.auth.service.JwtService;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** JWT_SECRET berilmasa yoki qisqa bo'lsa ilova aniq xabar bilan to'xtaydi. */
class JwtServiceTest {

    @Test
    void missingSecretFailsFast() {
        assertThatThrownBy(() -> new JwtService("", Duration.ofHours(24)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void shortSecretFailsFast() {
        assertThatThrownBy(() -> new JwtService("qisqa", Duration.ofHours(24)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("qisqa");
    }
}
