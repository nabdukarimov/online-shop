package uz.shop.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import uz.shop.common.security.BotTokenFilter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** BOT_SERVICE_TOKEN berilmasa, hech qanday sarlavha (bo'sh ham) bot huquqini bermaydi; qisqa token — ishga tushmaydi. */
class BotTokenFilterTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void blankConfiguredTokenNeverAuthenticates() throws Exception {
        BotTokenFilter filter = new BotTokenFilter("");
        for (String header : new String[]{null, "", "anything"}) {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/bot/events");
            if (header != null) {
                request.addHeader(BotTokenFilter.HEADER, header);
            }
            filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
            assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        }
    }

    @Test
    void correctTokenGivesBotRole() throws Exception {
        String token = "unit-test-bot-service-token-0123456789";
        BotTokenFilter filter = new BotTokenFilter(token);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/bot/events");
        request.addHeader(BotTokenFilter.HEADER, token);
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting(Object::toString).containsExactly("ROLE_BOT");
    }

    @Test
    void shortConfiguredTokenFailsStartup() {
        assertThatThrownBy(() -> new BotTokenFilter("short-token"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BOT_SERVICE_TOKEN");
    }
}
