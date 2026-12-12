package cd.immo.api.service;

import cd.immo.api.config.AppProperties;
import cd.immo.api.entity.RefreshToken;
import cd.immo.api.entity.User;
import cd.immo.api.exception.ApiException;
import cd.immo.api.exception.UnauthorizedException;
import cd.immo.api.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/** Émission, rotation et révocation des refresh tokens. */
@Service
@RequiredArgsConstructor
@Slf4j
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository repository;
    private final AppProperties props;

    /** Crée un refresh token pour l'utilisateur et retourne sa valeur en clair (remise une seule fois au client). */
    @Transactional
    public String issue(User user) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = Instant.now();
        repository.save(RefreshToken.builder()
                .user(user)
                .tokenHash(hash(raw))
                .createdAt(now)
                .expiresAt(now.plusMillis(props.jwt().refreshExpirationMs()))
                .build());
        return raw;
    }

    /**
     * Consomme un refresh token valide et retourne son utilisateur ; le jeton est révoqué (l'appelant en émet un neuf).
     * Un jeton déjà révoqué présenté à nouveau révoque toutes les sessions de l'utilisateur.
     * <p>
     * noRollbackFor : la révocation globale doit être enregistrée même si l'exception est levée.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public User consume(String raw) {
        Instant now = Instant.now();
        RefreshToken token = repository.findByTokenHash(hash(raw)).orElseThrow(RefreshTokenService::invalid);
        User user = token.getUser();
        if (token.getRevokedAt() != null) {
            log.warn("Refresh token réutilisé pour l'utilisateur {} : révocation de toutes ses sessions.", user.getId());
            revokeAll(user);
            throw invalid();
        }
        if (!token.isActive(now) || !user.isEnabled()) {
            throw invalid();
        }
        token.setRevokedAt(now);
        return user;
    }

    /** Déconnexion : révoque ce jeton s'il existe (sans erreur s'il est inconnu). */
    @Transactional
    public void revoke(String raw) {
        repository.findByTokenHash(hash(raw)).ifPresent(t -> {
            if (t.getRevokedAt() == null) {
                t.setRevokedAt(Instant.now());
            }
        });
    }

    /** Révoque toutes les sessions (changement de mot de passe, désactivation, vol présumé). */
    @Transactional
    public void revokeAll(User user) {
        repository.revokeAllForUser(user.getId(), Instant.now());
    }

    public long getExpirationSeconds() {
        return props.jwt().refreshExpirationMs() / 1000;
    }

    /** Purge quotidienne (3 h) des jetons expirés ou révoqués depuis plus de 7 jours. */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void purge() {
        int deleted = repository.deleteObsolete(Instant.now().minus(Duration.ofDays(7)));
        if (deleted > 0) {
            log.info("{} refresh tokens obsolètes supprimés.", deleted);
        }
    }

    static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static UnauthorizedException invalid() {
        return new UnauthorizedException("REFRESH_TOKEN_INVALID",
                "Session expirée ou invalide. Veuillez vous reconnecter.");
    }
}
