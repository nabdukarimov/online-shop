package uz.shop.bot.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;
import uz.shop.bot.backend.BackendClient;
import uz.shop.bot.service.EventProcessor;
import uz.shop.bot.service.LinkCommandHandler;
import uz.shop.bot.service.UpdatePoller;
import uz.shop.bot.telegram.TelegramClient;

import java.time.Clock;
import java.time.Duration;

@Configuration
@EnableScheduling
public class BotConfig {

    /** Token bo'sh bo'lsa Telegram qismi (klient, polling, hodisalar) umuman yaratilmaydi. */
    static final String TELEGRAM_ON = "!'${bot.telegram-token:}'.isBlank()";

    private static final Logger log = LoggerFactory.getLogger(BotConfig.class);

    /** Telegram long polling: server 25 s kutadi, o'qish timeout'i undan katta bo'lishi shart. */
    public static final int LONG_POLL_SECONDS = 25;

    private static SimpleClientHttpRequestFactory factory(Duration read) {
        var f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout((int) Duration.ofSeconds(5).toMillis());
        f.setReadTimeout((int) read.toMillis());
        return f;
    }

    @Bean
    BackendClient backendClient(BotProperties props) {
        RestClient http = RestClient.builder()
                .baseUrl(props.backendUrl())
                .requestFactory(factory(Duration.ofSeconds(10)))
                .defaultHeader("X-Bot-Token", props.serviceToken())
                .build();
        return new BackendClient(http);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    @ConditionalOnExpression(TELEGRAM_ON)
    TelegramClient telegramClient(BotProperties props) {
        RestClient http = RestClient.builder()
                .baseUrl(props.telegramApiUrl())
                .requestFactory(factory(Duration.ofSeconds(LONG_POLL_SECONDS + 10)))
                .build();
        return new TelegramClient(http, props.telegramToken());
    }

    @Bean
    @ConditionalOnExpression(TELEGRAM_ON)
    EventProcessor eventProcessor(BackendClient backend, TelegramClient telegram, BotProperties props, Clock clock) {
        return new EventProcessor(backend, telegram, props.adminChatId(), clock);
    }

    @Bean
    @ConditionalOnExpression(TELEGRAM_ON)
    UpdatePoller updatePoller(TelegramClient telegram, BackendClient backend) {
        return new UpdatePoller(telegram, new LinkCommandHandler(backend, telegram));
    }

    @EventListener(ApplicationReadyEvent.class)
    void report(ApplicationReadyEvent e) {
        BotProperties props = e.getApplicationContext().getBean(BotProperties.class);
        if (!props.telegramEnabled()) {
            log.warn("TELEGRAM_BOT_TOKEN berilmagan — Telegram qismi (hodisalar va /start) ishga tushmadi");
        }
    }
}
