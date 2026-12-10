package uz.shop.bot.backend;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

/** Backend REST API mijozi (docs/api.md, 6-bo'lim). Bazaga to'g'ridan-to'g'ri ulanish yo'q. */
public class BackendClient {

    private final RestClient http;

    public BackendClient(RestClient http) {
        this.http = http;
    }

    public List<BotEvent> fetchEvents(int limit) {
        try {
            List<BotEvent> events = http.get()
                    .uri("/api/bot/events?limit={limit}", limit)
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<BotEvent>>() { });
            return events == null ? List.of() : events;
        } catch (RestClientResponseException e) {
            throw new BackendException("events: HTTP " + e.getStatusCode().value());
        } catch (RestClientException e) {
            throw new BackendException("events: backend javob bermadi (" + e.getClass().getSimpleName() + ")");
        }
    }

    /** Takroriy yoki yo'q hodisa (404) ham muvaffaqiyat deb olinadi — baribir qayta yuborilmaydi. */
    public void ack(long eventId) {
        try {
            http.post().uri("/api/bot/events/{id}/ack", eventId).retrieve().toBodilessEntity();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                return;
            }
            throw new BackendException("ack: HTTP " + e.getStatusCode().value());
        } catch (RestClientException e) {
            throw new BackendException("ack: backend javob bermadi (" + e.getClass().getSimpleName() + ")");
        }
    }

    public LinkResult link(String code, long chatId) {
        try {
            JsonNode body = http.post()
                    .uri("/api/bot/telegram-link")
                    .body(Map.of("code", code, "chatId", chatId))
                    .retrieve()
                    .body(JsonNode.class);
            String name = body != null && body.hasNonNull("fullName") ? body.get("fullName").asText() : "";
            return new LinkResult.Linked(name);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            if (status == 404) {
                return new LinkResult.InvalidCode();
            }
            if (status == 429) {
                return new LinkResult.TooManyAttempts(parseRetryAfter(e.getResponseHeaders() == null
                        ? null : e.getResponseHeaders().getFirst("Retry-After")));
            }
            throw new BackendException("telegram-link: HTTP " + status);
        } catch (RestClientException e) {
            throw new BackendException("telegram-link: backend javob bermadi (" + e.getClass().getSimpleName() + ")");
        }
    }

    private static long parseRetryAfter(String header) {
        try {
            return Math.max(1, Long.parseLong(header.trim()));
        } catch (RuntimeException e) {
            return 900; // sarlavha yo'q/noto'g'ri: backend bloki 15 daqiqa
        }
    }
}
