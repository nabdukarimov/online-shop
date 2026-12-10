package uz.shop.bot.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Telegram Bot API mijozi (RestClient). Token URL ichida bo'ladi, shuning uchun istisnolar
 * hech qachon asl xabar/URL bilan tashqariga chiqmaydi — faqat tozalangan matn.
 */
public class TelegramClient {

    private static final Pattern TOKEN_IN_URL = Pattern.compile("bot\\d+:[A-Za-z0-9_-]+");

    private final RestClient http;
    private final String token;

    public TelegramClient(RestClient http, String token) {
        this.http = http;
        this.token = token;
    }

    public void sendMessage(String chatId, String text) {
        call("sendMessage", Map.of("chat_id", chatId, "text", text, "disable_web_page_preview", true));
    }

    public List<Update> getUpdates(long offset, int timeoutSeconds) {
        JsonNode resp = call("getUpdates", Map.of(
                "offset", offset, "timeout", timeoutSeconds, "allowed_updates", List.of("message")));
        List<Update> out = new ArrayList<>();
        JsonNode result = resp == null ? null : resp.get("result");
        if (result == null || !result.isArray()) {
            return out;
        }
        for (JsonNode u : result) {
            JsonNode msg = u.get("message");
            Long chatId = null;
            String chatType = null;
            String text = null;
            if (msg != null && msg.hasNonNull("text") && msg.path("chat").hasNonNull("id")) {
                chatId = msg.get("chat").get("id").asLong();
                chatType = msg.get("chat").path("type").asText(null);
                text = msg.get("text").asText();
            }
            out.add(new Update(u.path("update_id").asLong(), chatId, chatType, text));
        }
        return out;
    }

    private JsonNode call(String method, Object body) {
        try {
            JsonNode resp = http.post()
                    .uri("/bot{token}/" + method, token)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (resp != null && resp.has("ok") && !resp.get("ok").asBoolean()) {
                throw new TelegramException(method + ": ok=false", false, 0);
            }
            return resp;
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            boolean permanent = status == 400 || status == 403;
            long retryAfter = 0;
            if (status == 429) {
                retryAfter = parseRetryAfter(e);
            }
            throw new TelegramException(method + ": HTTP " + status + " " + describe(e), permanent, retryAfter);
        } catch (RestClientException e) {
            throw new TelegramException(method + ": ulanib bo'lmadi (" + e.getClass().getSimpleName() + ")", false, 0);
        }
    }

    private long parseRetryAfter(RestClientResponseException e) {
        try {
            long v = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(e.getResponseBodyAsString()).path("parameters").path("retry_after").asLong(0);
            if (v > 0) {
                return v;
            }
        } catch (Exception ignored) {
            // tana JSON emas — standart qiymat
        }
        return 5;
    }

    /** Telegram'ning `description` maydoni (masalan "chat not found"); tokendan tozalangan. */
    private String describe(RestClientResponseException e) {
        try {
            String d = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readTree(e.getResponseBodyAsString()).path("description").asText("");
            return redact(d);
        } catch (Exception ex) {
            return "";
        }
    }

    String redact(String s) {
        return TOKEN_IN_URL.matcher(s.replace(token, "***")).replaceAll("bot***");
    }
}
