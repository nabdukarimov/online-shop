package uz.shop.bot.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class TelegramTokenCheck {

    private static final Logger log = LoggerFactory.getLogger(TelegramTokenCheck.class);

    private final BotProperties props;

    public TelegramTokenCheck(BotProperties props) {
        this.props = props;
    }

    @EventListener(ApplicationReadyEvent.class)
    void warnIfMissing() {
        if (props.telegramToken() == null || props.telegramToken().isBlank()) {
            log.warn("Telegram token berilmagan — 5-bosqichda ulanadi");
        }
    }
}
