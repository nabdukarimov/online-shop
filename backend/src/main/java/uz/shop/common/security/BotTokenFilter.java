package uz.shop.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * Faqat /api/bot/** zanjirida turadi: "X-Bot-Token" = BOT_SERVICE_TOKEN bo'lsa — ROLE_BOT beriladi.
 * Taqqoslash doimiy vaqtli (MessageDigest.isEqual SHA-256 xeshlar ustida — uzunlik ham sizmaydi):
 * javob vaqtiga qarab tokenni belgima-belgi topib bo'lmaydi.
 * Token sozlanmagan bo'lsa bot endpointlari har doim 401 (ilova baribir ishga tushadi).
 * Token berilgan, lekin 32 baytdan qisqa bo'lsa — ilova ishga tushmaydi (JWT_SECRET dagi kabi):
 * qisqa tokenni terib topish oson.
 */
public class BotTokenFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Bot-Token";
    static final int MIN_TOKEN_BYTES = 32;
    private static final Logger log = LoggerFactory.getLogger(BotTokenFilter.class);

    private final byte[] expectedHash;

    public BotTokenFilter(String serviceToken) {
        if (serviceToken == null || serviceToken.isBlank()) {
            log.warn("BOT_SERVICE_TOKEN berilmagan — /api/bot/** endpointlari har doim 401 qaytaradi");
            this.expectedHash = null;
        } else {
            if (serviceToken.getBytes(StandardCharsets.UTF_8).length < MIN_TOKEN_BYTES) {
                throw new IllegalStateException(
                        "BOT_SERVICE_TOKEN juda qisqa: kamida " + MIN_TOKEN_BYTES + " belgi kerak.");
            }
            this.expectedHash = sha256(serviceToken);
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String provided = request.getHeader(HEADER);
        if (expectedHash != null && provided != null && MessageDigest.isEqual(sha256(provided), expectedHash)) {
            var auth = new UsernamePasswordAuthenticationToken("bot", null,
                    List.of(new SimpleGrantedAuthority("ROLE_BOT")));
            SecurityContextHolder.getContext().setAuthentication(auth);
        }
        chain.doFilter(request, response);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
