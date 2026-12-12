package cd.immo.api.security;

import cd.immo.api.config.AppProperties;
import cd.immo.api.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.DecodingException;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;

/**
 * Génération et validation des jetons d'accès JWT (HMAC-SHA).
 * <p>
 * Le secret est une clé Base64 d'au moins 32 octets, fournie par la variable JWT_SECRET (aucune valeur par défaut).
 * Chaque jeton porte la « version de jeton » de l'utilisateur (claim {@code ver}) : l'incrémenter
 * (changement de mot de passe, désactivation) invalide immédiatement tous les jetons déjà émis.
 */
@Service
@RequiredArgsConstructor
public class JwtService {

    static final String CLAIM_UID = "uid";
    static final String CLAIM_ROLE = "role";
    static final String CLAIM_VERSION = "ver";
    private static final int MIN_KEY_BYTES = 32;

    private final AppProperties props;
    private SecretKey key;

    @PostConstruct
    void init() {
        String secret = props.jwt().secret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET est obligatoire (générer avec : openssl rand -base64 64).");
        }
        byte[] bytes;
        try {
            bytes = Decoders.BASE64.decode(secret.trim());
        } catch (DecodingException e) {
            throw new IllegalStateException("JWT_SECRET doit être encodé en Base64 (openssl rand -base64 64).", e);
        }
        if (bytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("JWT_SECRET doit contenir au moins " + MIN_KEY_BYTES + " octets une fois décodé.");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    public String generateToken(User user) {
        Date now = new Date();
        return Jwts.builder()
                .subject(user.getEmail())
                .issuer(props.jwt().issuer())
                .claim(CLAIM_UID, user.getId())
                .claim(CLAIM_ROLE, user.getRole().name())
                .claim(CLAIM_VERSION, user.getTokenVersion())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + props.jwt().expirationMs()))
                .signWith(key)
                .compact();
    }

    /**
     * Vérifie la signature, l'émetteur et l'expiration, puis retourne les claims.
     *
     * @throws io.jsonwebtoken.JwtException si le jeton est invalide, falsifié ou expiré
     */
    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer(props.jwt().issuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** @throws io.jsonwebtoken.JwtException si le jeton est invalide, falsifié ou expiré */
    public String extractUsername(String token) {
        return parse(token).getSubject();
    }

    /** Le jeton (déjà vérifié par {@link #parse}) correspond-il toujours à cet utilisateur et à sa version de jeton ? */
    public boolean isValidFor(Claims claims, User user) {
        Number version = claims.get(CLAIM_VERSION, Number.class);
        return claims.getSubject() != null
                && claims.getSubject().equalsIgnoreCase(user.getUsername())
                && version != null && version.intValue() == user.getTokenVersion();
    }

    public boolean isTokenValid(String token, User user) {
        return isValidFor(parse(token), user);
    }

    public long getExpirationSeconds() {
        return props.jwt().expirationMs() / 1000;
    }
}
