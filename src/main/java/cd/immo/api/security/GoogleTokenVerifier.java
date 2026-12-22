package cd.immo.api.security;

import cd.immo.api.exception.GoogleLoginUnavailableException;
import cd.immo.api.exception.UnauthorizedException;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;

/**
 * Vérifie les ID Tokens Google : signature, émetteur, expiration et destinataire (GOOGLE_CLIENT_IDS).
 * Sans cette variable, la connexion Google est désactivée et le reste de l'API fonctionne normalement.
 */
@Component
@Slf4j
public class GoogleTokenVerifier {

    private final List<String> clientIds;
    private final GoogleIdTokenVerifier verifier;

    @Autowired
    public GoogleTokenVerifier(@Value("${app.google.client-ids:}") List<String> clientIds) {
        this(clientIds, new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(clean(clientIds))
                .build());
    }

    GoogleTokenVerifier(List<String> clientIds, GoogleIdTokenVerifier verifier) {
        this.clientIds = clean(clientIds);
        this.verifier = verifier;
        if (this.clientIds.isEmpty()) {
            log.info("GOOGLE_CLIENT_IDS absent : connexion avec Google désactivée.");
        }
    }

    /** ID client à utiliser par les pages web servies par l'API, ou {@code null} si Google est désactivé. */
    public String webClientId() {
        return clientIds.isEmpty() ? null : clientIds.get(0);
    }

    public GoogleIdentity verify(String idToken) {
        if (clientIds.isEmpty()) {
            throw new GoogleLoginUnavailableException("La connexion avec Google n'est pas encore configurée.");
        }
        GoogleIdToken token;
        try {
            token = verifier.verify(idToken);
        } catch (IOException e) {
            log.error("Clés publiques de Google inaccessibles : {}", e.getMessage());
            throw new GoogleLoginUnavailableException("Google est momentanément inaccessible. Réessayez dans un instant.");
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw invalid();
        }
        if (token == null) {
            throw invalid();
        }
        GoogleIdToken.Payload payload = token.getPayload();
        if (payload.getSubject() == null || payload.getEmail() == null) {
            throw invalid();
        }
        return new GoogleIdentity(payload.getSubject(), payload.getEmail().trim().toLowerCase(),
                Boolean.TRUE.equals(payload.getEmailVerified()), payload.getHostedDomain(),
                (String) payload.get("given_name"), (String) payload.get("family_name"), (String) payload.get("picture"));
    }

    private static List<String> clean(List<String> ids) {
        return ids.stream().map(String::trim).filter(id -> !id.isEmpty()).toList();
    }

    private static UnauthorizedException invalid() {
        return new UnauthorizedException("GOOGLE_TOKEN_INVALID", "La connexion avec Google a échoué. Réessayez.");
    }
}
