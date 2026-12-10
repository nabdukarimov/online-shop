package uz.shop.bot.backend;

import com.fasterxml.jackson.databind.JsonNode;

/** Backend outbox hodisasi (`GET /api/bot/events`). */
public record BotEvent(long id, String type, JsonNode payload) {
}
