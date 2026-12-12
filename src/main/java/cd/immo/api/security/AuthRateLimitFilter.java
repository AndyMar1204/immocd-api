package cd.immo.api.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.OptionalLong;

/**
 * Limite le nombre d'appels POST /api/auth/** par adresse IP (connexion, inscription, refresh).
 * Derrière un proxy inverse, activer {@code server.forward-headers-strategy: native} pour que
 * {@link HttpServletRequest#getRemoteAddr()} retourne l'adresse réelle du client.
 * <p>
 * Instancié dans {@code SecurityConfig} (pas un bean Spring, pour ne pas être enregistré deux fois).
 */
@RequiredArgsConstructor
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final String AUTH_PREFIX = "/api/auth/";

    private final RateLimiter rateLimiter;
    private final ErrorResponseWriter errorWriter;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equalsIgnoreCase(request.getMethod()) || !request.getRequestURI().startsWith(AUTH_PREFIX);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key = "ip:" + request.getRemoteAddr() + ":" + request.getRequestURI();
        OptionalLong retryAfter = rateLimiter.tryAcquire(key);
        if (retryAfter.isPresent()) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter.getAsLong()));
            errorWriter.write(request, response, HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS",
                    "Trop de tentatives. Réessayez dans " + retryAfter.getAsLong() + " secondes.");
            return;
        }
        chain.doFilter(request, response);
    }
}
