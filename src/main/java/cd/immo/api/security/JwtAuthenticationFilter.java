package cd.immo.api.security;

import cd.immo.api.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Lit le jeton « Authorization: Bearer ... », le valide et place l'utilisateur dans le contexte de sécurité.
 * L'utilisateur est rechargé en base à chaque requête : un changement de rôle, une désactivation de compte
 * ou un changement de mot de passe (version de jeton) prend effet immédiatement.
 * <p>
 * Ce filtre n'est volontairement PAS un bean Spring : il est instancié dans {@code SecurityConfig}.
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String JWT_ERROR_CODE = "jwt.error.code";
    public static final String JWT_ERROR_MESSAGE = "jwt.error.message";

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }

        String token = header.substring(7).trim();
        try {
            Claims claims = jwtService.parse(token); // une seule vérification de signature par requête
            String username = claims.getSubject();
            if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                if (userDetails instanceof User user && user.isEnabled() && jwtService.isValidFor(claims, user)) {
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            user, null, user.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                } else {
                    markInvalid(request);
                }
            }
        } catch (ExpiredJwtException e) {
            request.setAttribute(JWT_ERROR_CODE, "TOKEN_EXPIRED");
            request.setAttribute(JWT_ERROR_MESSAGE, "Votre session a expiré. Veuillez vous reconnecter.");
        } catch (JwtException | IllegalArgumentException | UsernameNotFoundException e) {
            markInvalid(request);
        }
        chain.doFilter(request, response);
    }

    private static void markInvalid(HttpServletRequest request) {
        request.setAttribute(JWT_ERROR_CODE, "TOKEN_INVALID");
        request.setAttribute(JWT_ERROR_MESSAGE, "Jeton d'authentification invalide ou révoqué.");
    }
}
