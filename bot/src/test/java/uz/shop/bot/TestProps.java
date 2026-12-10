package uz.shop.bot;

import java.time.Duration;
import uz.shop.bot.config.BotProperties;

public final class TestProps {

    public static final String SERVICE_TOKEN = "s".repeat(40);
    public static final String TELEGRAM_TOKEN = "123456:SECRET-telegram-token";

    private TestProps() {
    }

    public static BotProperties props() {
        return new BotProperties("http://backend:8080", SERVICE_TOKEN,
                new BotProperties.Telegram(TELEGRAM_TOKEN, "https://api.telegram.org"), "111", Duration.ofSeconds(2));
    }
}
