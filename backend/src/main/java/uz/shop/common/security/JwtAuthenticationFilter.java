package uz.shop.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import uz.shop.auth.service.JwtService;

import java.io.IOException;
import java.util.List;

/**
 * "Authorization: Bearer <JWT>" ni tekshiradi. Token to'g'ri bo'lsa — SecurityContext'ga
 * userId (principal) va ROLE_<rol> qo'yiladi. Noto'g'ri/muddati o'tgan bo'lsa — so'rov anonim qoladi,
 * himoyalangan endpointda esa RestAuthHandlers 401 UNAUTHORIZED qaytaradi.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER)) {
            jwtService.parse(header.substring(BEARER.length()).trim()).ifPresent(principal -> {
                var auth = new UsernamePasswordAuthenticationToken(principal.userId(), null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + principal.role().name())));
                SecurityContextHolder.getContext().setAuthentication(auth);
            });
        }
        chain.doFilter(request, response);
    }
}
