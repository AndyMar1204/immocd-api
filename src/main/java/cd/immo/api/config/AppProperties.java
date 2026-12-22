package cd.immo.api.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * Propriétés applicatives (préfixe « app » dans application.yml).
 * Validées au démarrage : l'application refuse de démarrer si une valeur obligatoire manque.
 */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(@Valid @NotNull Jwt jwt, Cors cors, Upload upload, Admin admin,
                            @Valid RateLimit rateLimit, AppVersion version){

    /**
     * @param secret              clé HMAC encodée en Base64 (32 octets minimum une fois décodée), sans valeur par défaut
     * @param expirationMs        durée de vie du jeton d'accès
     * @param refreshExpirationMs durée de vie du refresh token
     */
    public record Jwt(
            @NotBlank(message = "JWT_SECRET est obligatoire (générer avec : openssl rand -base64 64)") String secret,
            @Positive long expirationMs,
            @Positive long refreshExpirationMs,
            @NotBlank String issuer) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Upload(String dir) {
    }

    public record Admin(String email, String password, String firstName, String lastName) {
    }

    /** Limitation de débit des routes d'authentification. */
    public record RateLimit(@Min(1) int maxAttempts, @Min(1) long windowSeconds) {
    }

    /** Valeurs par défaut si la section « rate-limit » est absente. */
    public RateLimit rateLimitOrDefault() {
        return rateLimit != null ? rateLimit : new RateLimit(10, 60);
    }

    public record AppVersion(String version){}
}
