package cd.immo.api.security;

import cd.immo.api.config.AppProperties;
import cd.immo.api.entity.User;
import cd.immo.api.enums.Role;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    /** 40 octets encodés en Base64. */
    private static final String SECRET = "MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDEyMzQ1Njc4OQ==";

    private JwtService newService(String secret, long expirationMs) {
        AppProperties props = new AppProperties(
                new AppProperties.Jwt(secret, expirationMs, 60_000, "test-issuer"), null, null, null, null, null);
        JwtService service = new JwtService(props);
        service.init();
        return service;
    }

    private JwtService newService(long expirationMs) {
        return newService(SECRET, expirationMs);
    }

    private User user() {
        return User.builder().id(1L).firstName("A").lastName("B").email("a@b.cd")
                .password("x").role(Role.AGENT).build();
    }

    @Test
    void generatedTokenIsValidForItsUser() {
        JwtService service = newService(60_000);
        String token = service.generateToken(user());

        assertThat(service.extractUsername(token)).isEqualTo("a@b.cd");
        assertThat(service.isTokenValid(token, user())).isTrue();
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService service = newService(60_000);
        String token = service.generateToken(user()) + "x";

        assertThatThrownBy(() -> service.extractUsername(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService service = newService(-1_000);
        String token = service.generateToken(user());

        assertThatThrownBy(() -> service.extractUsername(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tokenIsRevokedWhenTokenVersionChanges() {
        JwtService service = newService(60_000);
        User user = user();
        String token = service.generateToken(user);

        user.revokeIssuedTokens(); // ex. changement de mot de passe

        assertThat(service.isTokenValid(token, user)).isFalse();
    }

    @Test
    void missingSecretPreventsStartup() {
        assertThatThrownBy(() -> newService("", 60_000))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("JWT_SECRET");
    }

    @Test
    void shortSecretPreventsStartup() {
        assertThatThrownBy(() -> newService("c2hvcnQ=", 60_000)) // « short » : 5 octets
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("32 octets");
    }

    @Test
    void nonBase64SecretPreventsStartup() {
        assertThatThrownBy(() -> newService("ceci n'est pas du base64 !!!", 60_000))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Base64");
    }
}
