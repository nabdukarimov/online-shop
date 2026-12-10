package uz.shop.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * 4-bosqich skeleti: bot konteyneri backend'ni topa olishini va X-Bot-Token qabul qilinishini tekshiradi.
 *
 * <p>Har 30 soniyada {@code GET /api/bot/events?limit=1} so'raladi — bu faqat o'qish, hodisa
 * ack qilinmaydi, ya'ni hech narsa "yetkazilgan" deb belgilanmaydi. Log faqat holat o'zgarganda yoziladi.
 * 5-bosqichda shu joyda hodisalarni Telegram'ga yuborish mantiqi paydo bo'ladi.
 */
@Component
public class BackendConnectionCheck {

    private static final Logger log = LoggerFactory.getLogger(BackendConnectionCheck.class);

    private final RestClient client;
    private final String backendUrl;
    private String lastState = "";

    public BackendConnectionCheck(@Value("${app.backend-url}") String backendUrl,
                                  @Value("${app.service-token}") String serviceToken) {
        if (serviceToken == null || serviceToken.isBlank()) {
            throw new IllegalStateException("BOT_SERVICE_TOKEN berilmagan — .env faylini tekshiring");
        }
        this.backendUrl = backendUrl;
        this.client = RestClient.builder()
                .baseUrl(backendUrl)
                .defaultHeader("X-Bot-Token", serviceToken)
                .build();
    }

    @Scheduled(initialDelay = 0, fixedDelay = 30_000)
    public void check() {
        String state;
        try {
            HttpStatusCode status = client.get()
                    .uri("/api/bot/events?limit=1")
                    .retrieve()
                    .toBodilessEntity()
                    .getStatusCode();
            state = "OK: backend ulandi, X-Bot-Token qabul qilindi (" + status.value() + ")";
        } catch (RestClientResponseException e) {
            state = e.getStatusCode().value() == 401
                    ? "XATO: backend X-Bot-Token'ni rad etdi (401) — BOT_SERVICE_TOKEN backend va botda bir xilmi?"
                    : "XATO: backend javobi " + e.getStatusCode().value();
        } catch (RestClientException e) {
            state = "XATO: backend'ga ulanib bo'lmadi (" + backendUrl + ")";
        }
        if (!state.equals(lastState)) {
            if (state.startsWith("OK")) log.info(state); else log.warn(state);
            lastState = state;
        }
    }
}
