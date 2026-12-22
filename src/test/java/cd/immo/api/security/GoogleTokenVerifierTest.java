package cd.immo.api.security;

import cd.immo.api.exception.GoogleLoginUnavailableException;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.googleapis.auth.oauth2.GooglePublicKeysManager;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.json.webtoken.JsonWebSignature;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Vérifie de vrais jetons signés (RS256) avec une clé de test à la place de celle de Google. */
class GoogleTokenVerifierTest {

    private static final String CLIENT_ID = "123-abc.apps.googleusercontent.com";
    private static final String GOOGLE = "https://accounts.google.com";

    private static KeyPair googleKey;
    private static KeyPair otherKey;
    private static GoogleTokenVerifier verifier;

    @BeforeAll
    static void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        googleKey = generator.generateKeyPair();
        otherKey = generator.generateKeyPair();
        GooglePublicKeysManager keys = mock(GooglePublicKeysManager.class);
        when(keys.getPublicKeys()).thenReturn(List.of(googleKey.getPublic()));
        when(keys.getJsonFactory()).thenReturn(GsonFactory.getDefaultInstance());
        verifier = new GoogleTokenVerifier(List.of(CLIENT_ID),
                new GoogleIdTokenVerifier.Builder(keys).setAudience(List.of(CLIENT_ID)).build());
    }

    @Test
    void readsTheIdentityOfAValidToken() throws Exception {
        GoogleIdentity identity = verifier.verify(token(googleKey, CLIENT_ID, GOOGLE, 3600));

        assertThat(identity).isEqualTo(new GoogleIdentity("google-1", "ruth@gmail.com", true, null,
                "Ruth", "Kasongo", "https://lh3.googleusercontent.com/a/photo"));
    }

    @Test
    void refusesForgedForeignOrExpiredTokens() throws Exception {
        for (String token : List.of(
                token(otherKey, CLIENT_ID, GOOGLE, 3600),
                token(googleKey, "autre-application.apps.googleusercontent.com", GOOGLE, 3600),
                token(googleKey, CLIENT_ID, "https://faux-google.example", 3600),
                token(googleKey, CLIENT_ID, GOOGLE, -3600),
                "pas-un-jeton", "a.b.c")) {
            assertThatThrownBy(() -> verifier.verify(token))
                    .hasFieldOrPropertyWithValue("code", "GOOGLE_TOKEN_INVALID");
        }
    }

    @Test
    void isDisabledWithoutClientId() {
        GoogleTokenVerifier disabled = new GoogleTokenVerifier(List.of(" "));

        assertThat(disabled.webClientId()).isNull();
        assertThatThrownBy(() -> disabled.verify("jeton")).isInstanceOf(GoogleLoginUnavailableException.class);
    }

    private static String token(KeyPair key, String audience, String issuer, long expiresIn) throws Exception {
        long now = Instant.now().getEpochSecond();
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload();
        payload.setSubject("google-1").setAudience(audience).setIssuer(issuer)
                .setIssuedAtTimeSeconds(now + Math.min(0, expiresIn * 2)).setExpirationTimeSeconds(now + expiresIn);
        payload.setEmail("Ruth@gmail.com").setEmailVerified(true);
        payload.set("given_name", "Ruth");
        payload.set("family_name", "Kasongo");
        payload.set("picture", "https://lh3.googleusercontent.com/a/photo");
        return JsonWebSignature.signUsingRsaSha256(key.getPrivate(), GsonFactory.getDefaultInstance(),
                new JsonWebSignature.Header().setAlgorithm("RS256"), payload);
    }
}
