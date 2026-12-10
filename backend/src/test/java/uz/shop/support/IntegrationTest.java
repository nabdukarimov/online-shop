package uz.shop.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import uz.shop.auth.entity.Role;
import uz.shop.auth.entity.User;
import uz.shop.auth.repository.UserRepository;
import uz.shop.common.security.LoginRateLimiter;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integratsiya testlari uchun asos: haqiqiy PostgreSQL (shop_test) + Flyway migratsiyalari + MockMvc.
 * Har test oldidan barcha jadvallar tozalanadi va IP limit hisoblagichi nolga tushadi — testlar bir-biriga ta'sir qilmaydi.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTest {

    protected static final String CUSTOMER_PHONE = "+998901234567";
    protected static final String CUSTOMER_PASS = "maxfiy123";
    protected static final String ADMIN_PHONE = "+998900000001";
    protected static final String ADMIN_PASS = "Admin12345";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper json;
    @Autowired
    protected JdbcTemplate jdbc;
    @Autowired
    protected UserRepository userRepository;
    @Autowired
    protected PasswordEncoder passwordEncoder;
    @Autowired
    protected LoginRateLimiter loginRateLimiter;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("""
                TRUNCATE telegram_link_codes, notification_events, order_items, orders,
                         cart_items, products, categories, users RESTART IDENTITY CASCADE
                """);
        loginRateLimiter.reset();
    }

    protected String toJson(Object body) throws Exception {
        return json.writeValueAsString(body);
    }

    protected JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    protected ResultActions postJson(String url, Object body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(toJson(body)));
    }

    protected ResultActions login(String phone, String pass) throws Exception {
        return postJson("/api/auth/login", Map.of("phone", phone, "password", pass));
    }

    /** Xaridorni ro'yxatdan o'tkazib, tokenini qaytaradi. */
    protected String customerToken(String phone) throws Exception {
        ResultActions r = postJson("/api/auth/register",
                Map.of("fullName", "Ali Valiyev", "phone", phone, "password", CUSTOMER_PASS))
                .andExpect(status().isCreated());
        return read(r).get("token").asText();
    }

    protected String customerToken() throws Exception {
        return customerToken(CUSTOMER_PHONE);
    }

    /** Admin bazaga to'g'ridan-to'g'ri yoziladi (register har doim CUSTOMER beradi), keyin login. */
    protected String adminToken() throws Exception {
        if (userRepository.findByPhone(ADMIN_PHONE).isEmpty()) {
            userRepository.save(new User("Administrator", ADMIN_PHONE, passwordEncoder.encode(ADMIN_PASS), Role.ADMIN));
        }
        ResultActions r = login(ADMIN_PHONE, ADMIN_PASS).andExpect(status().isOk());
        return read(r).get("token").asText();
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }
}
