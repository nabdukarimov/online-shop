package uz.shop.bot.config;

import java.net.ProxySelector;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;

/**
 * Barcha HTTP so'rovlarga vaqt chegarasi: backend yoki Telegram javob bermay qolsa, bot osilib qolmaydi.
 * O'qish chegarasi Telegram long polling (25 s) dan uzunroq.
 */
@Configuration
public class HttpConfig {

    @Bean
    RestClientCustomizer timeouts() {
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .proxy(ProxySelector.getDefault()) // korporativ proxy bo'lsa (https.proxyHost) — hisobga olinadi
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(40));
        // Buferlash: so'rov tanasi Content-Length bilan yuboriladi (chunked emas) — har qanday server tushunadi.
        return builder -> builder.requestFactory(new BufferingClientHttpRequestFactory(factory));
    }
}
