package uz.shop.auth;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import uz.shop.support.IntegrationTest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegrationTest extends IntegrationTest {

    @Test
    void registerThenLoginThenMe() throws Exception {
        JsonNode reg = read(postJson("/api/auth/register",
                Map.of("fullName", "Ali Valiyev", "phone", CUSTOMER_PHONE, "password", CUSTOMER_PASS))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.user.telegramLinked").value(false)));

        String token = read(login(CUSTOMER_PHONE, CUSTOMER_PASS).andExpect(status().isOk())).get("token").asText();

        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(reg.get("user").get("id").asLong()))
                .andExpect(jsonPath("$.fullName").value("Ali Valiyev"))
                .andExpect(jsonPath("$.phone").value(CUSTOMER_PHONE))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void passwordIsStoredAsBcryptHash() throws Exception {
        customerToken();
        String hash = userRepository.findByPhone(CUSTOMER_PHONE).orElseThrow().getPasswordHash();
        assertThat(hash).startsWith("$2").doesNotContain(CUSTOMER_PASS);
    }

    @Test
    void duplicatePhoneIsRejected() throws Exception {
        customerToken();
        postJson("/api/auth/register", Map.of("fullName", "Boshqa", "phone", CUSTOMER_PHONE, "password", "boshqaparol"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PHONE_TAKEN"));
    }

    @Test
    void registerValidation() throws Exception {
        postJson("/api/auth/register", Map.of("fullName", "A", "phone", "901234567", "password", "123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.length()").value(3));
    }

    @Test
    void registerRejectsPasswordLongerThan64() throws Exception {
        postJson("/api/auth/register", Map.of("fullName", "Ali Valiyev", "phone", CUSTOMER_PHONE, "password", "a".repeat(65)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[0].field").value("password"));
    }

    @Test
    void loginRejectsPasswordLongerThan64() throws Exception {
        login(CUSTOMER_PHONE, "a".repeat(65))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[0].field").value("password"));
    }

    @Test
    void wrongPasswordAndUnknownPhoneGiveSameError() throws Exception {
        customerToken();
        login(CUSTOMER_PHONE, "notogri-parol")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        login("+998909999999", CUSTOMER_PASS)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void fiveWrongPasswordsLockAccountEvenForCorrectPassword() throws Exception {
        customerToken();
        for (int i = 1; i <= 5; i++) {
            login(CUSTOMER_PHONE, "notogri-parol-" + i)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
        login(CUSTOMER_PHONE, CUSTOMER_PASS)
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"))
                .andExpect(jsonPath("$.details.retryAfterSeconds").isNumber());

        assertThat(userRepository.findByPhone(CUSTOMER_PHONE).orElseThrow().getLockedUntil()).isNotNull();
    }

    @Test
    void successfulLoginResetsFailedCounter() throws Exception {
        customerToken();
        for (int i = 0; i < 4; i++) {
            login(CUSTOMER_PHONE, "notogri-parol").andExpect(status().isUnauthorized());
        }
        login(CUSTOMER_PHONE, CUSTOMER_PASS).andExpect(status().isOk());
        for (int i = 0; i < 4; i++) {
            login(CUSTOMER_PHONE, "notogri-parol").andExpect(status().isUnauthorized());
        }
        // Ketma-ket emas edi (4 + muvaffaqiyat + 4) — blok yo'q.
        login(CUSTOMER_PHONE, CUSTOMER_PASS).andExpect(status().isOk());
    }

    @Test
    void tooManyLoginRequestsFromOneIp() throws Exception {
        for (int i = 0; i < 10; i++) {
            login("+99890000000" + i, "nimadir-parol").andExpect(status().isUnauthorized());
        }
        login("+998900000099", "nimadir-parol")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }

    @Test
    void meRequiresValidToken() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, bearer("buzilgan.token.qiymati")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
