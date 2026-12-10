package uz.shop.bot.backend;

import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import uz.shop.bot.config.BotProperties;

/**
 * Backend API mijozi. Bot ma'lumotni FAQAT shu yerdan oladi — bazaga ulanmaydi (CLAUDE.md qoidasi).
 * Har so'rovda {@code X-Bot-Token} yuboriladi; backend uni {@code BOT_SERVICE_TOKEN} bilan solishtiradi.
 */
@Component
public class BackendClient {

    private static final ParameterizedTypeReference<List<BotEvent>> EVENT_LIST = new ParameterizedTypeReference<>() {
    };

    private final RestClient client;

    public BackendClient(RestClient.Builder builder, BotProperties props) {
        this.client = builder
                .baseUrl(props.backendUrl())
                .defaultHeader("X-Bot-Token", props.serviceToken())
                .build();
    }

    /** Yetkazilmagan hodisalar, id bo'yicha o'sish tartibida. */
    public List<BotEvent> fetchEvents(int limit) {
        try {
            List<BotEvent> events = client.get()
                    .uri("/api/bot/events?limit={limit}", limit)
                    .retrieve()
                    .body(EVENT_LIST);
            return events == null ? List.of() : events;
        } catch (RestClientResponseException e) {
            throw new BackendException(describe(e, "hodisalarni olish"));
        } catch (RestClientException e) {
            throw new BackendException("backend'ga ulanib bo'lmadi (hodisalarni olish)");
        }
    }

    /** Hodisa yetkazildi. Takroriy ack ham 204; 404 — hodisa yo'q (allaqachon tozalangan), xato emas. */
    public void ack(long eventId) {
        try {
            client.post()
                    .uri("/api/bot/events/{id}/ack", eventId)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                return;
            }
            throw new BackendException(describe(e, "ack #" + eventId));
        } catch (RestClientException e) {
            throw new BackendException("backend'ga ulanib bo'lmadi (ack #" + eventId + ")");
        }
    }

    /** {@code /start KOD}: kodni xaridor akkauntiga bog'lash. */
    public LinkResult linkTelegram(String code, long chatId) {
        try {
            Map<?, ?> body = client.post()
                    .uri("/api/bot/telegram-link")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("code", code, "chatId", chatId))
                    .retrieve()
                    .body(Map.class);
            Object name = body == null ? null : body.get("fullName");
            return new LinkResult.Linked(name == null ? "" : name.toString());
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            if (status == 404 || status == 400) {
                return new LinkResult.InvalidCode();
            }
            if (status == 429) {
                return new LinkResult.TooManyAttempts(retryAfter(e.getResponseHeaders()));
            }
            throw new BackendException(describe(e, "telegram-link"));
        } catch (RestClientException e) {
            throw new BackendException("backend'ga ulanib bo'lmadi (telegram-link)");
        }
    }

    private static long retryAfter(HttpHeaders headers) {
        String value = headers == null ? null : headers.getFirst(HttpHeaders.RETRY_AFTER);
        try {
            return value == null ? 900 : Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return 900;
        }
    }

    private static String describe(RestClientResponseException e, String action) {
        int status = e.getStatusCode().value();
        if (status == 401) {
            return "backend X-Bot-Token'ni rad etdi (401) — BOT_SERVICE_TOKEN backend va botda bir xilmi?";
        }
        return "backend " + status + " qaytardi (" + action + ")";
    }
}
