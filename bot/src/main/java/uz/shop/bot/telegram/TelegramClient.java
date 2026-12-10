package uz.shop.bot.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import uz.shop.bot.config.BotProperties;

/**
 * Telegram Bot API'ning bizga kerakli ikki metodi: {@code sendMessage} va {@code getUpdates} (long polling).
 * Kutubxona o'rniga to'g'ridan-to'g'ri HTTP — kod kichik va har qadami ko'rinib turadi.
 *
 * <p>Xabarlar oddiy matn (parse_mode yo'q): mahsulot nomi yoki manzildagi {@code < > *} kabi belgilar
 * formatlashni buzmaydi va hech narsani "ekranlash" kerak emas.
 */
@Component
public class TelegramClient {

    /** Telegram bitta xabarga 4096 belgigacha ruxsat beradi. */
    public static final int MAX_TEXT_LENGTH = 4096;

    private final RestClient client;

    public TelegramClient(RestClient.Builder builder, BotProperties props) {
        this.client = builder
                .baseUrl(props.telegram().apiUrl() + "/bot" + props.telegram().token())
                .build();
    }

    public void sendMessage(long chatId, String text) {
        try {
            client.post()
                    .uri("/sendMessage")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("chat_id", chatId, "text", text))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            throw fromResponse(e, "sendMessage");
        } catch (RestClientException e) {
            throw new TelegramException("Telegram'ga ulanib bo'lmadi (sendMessage)", false);
        }
    }

    /**
     * Yangi xabarlarni kutadi: Telegram javobni {@code timeoutSeconds} gacha ushlab turadi (long polling).
     * {@code offset} — oxirgi ko'rilgan update_id + 1; shunda ko'rilganlari qayta kelmaydi.
     */
    public List<TelegramUpdate> getUpdates(long offset, int timeoutSeconds) {
        JsonNode body;
        try {
            body = client.get()
                    .uri(b -> b.path("/getUpdates")
                            .queryParam("offset", offset)
                            .queryParam("timeout", timeoutSeconds)
                            .queryParam("allowed_updates", "[\"message\"]")
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException e) {
            throw fromResponse(e, "getUpdates");
        } catch (RestClientException e) {
            throw new TelegramException("Telegram'ga ulanib bo'lmadi (getUpdates)", false);
        }
        List<TelegramUpdate> updates = new ArrayList<>();
        if (body == null || !body.path("ok").asBoolean(false)) {
            return updates;
        }
        for (JsonNode u : body.path("result")) {
            JsonNode message = u.path("message");
            JsonNode chat = message.path("chat");
            updates.add(new TelegramUpdate(
                    u.path("update_id").asLong(),
                    chat.isMissingNode() ? null : chat.path("id").asLong(),
                    chat.path("type").asText(null),
                    message.path("text").asText(null)));
        }
        return updates;
    }

    private static TelegramException fromResponse(RestClientResponseException e, String method) {
        int status = e.getStatusCode().value();
        // Telegram javobidagi "description" tokenni o'z ichiga olmaydi — log uchun xavfsiz.
        String description = "";
        try {
            JsonNode err = new com.fasterxml.jackson.databind.ObjectMapper().readTree(e.getResponseBodyAsString());
            description = err.path("description").asText("");
        } catch (Exception ignored) {
            // javob JSON emas — faqat status kodi bilan kifoyalanamiz
        }
        boolean permanent = status == 400 || status == 403;
        return new TelegramException("Telegram " + status + " (" + method + ") " + description, permanent);
    }
}
