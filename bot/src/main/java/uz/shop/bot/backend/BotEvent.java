package uz.shop.bot.backend;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

/** {@code GET /api/bot/events} dagi bitta hodisa (docs/api.md, 6-bo'lim). */
public record BotEvent(long id, String type, Instant createdAt, JsonNode payload) {
}
