package cd.immo.api.push;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Optional;

/**
 * Initialise Firebase Admin à partir de FIREBASE_CREDENTIALS (contenu JSON du compte de service, ce JSON
 * encodé en Base64, ou chemin vers le fichier). Sans cette variable, le push est simplement désactivé.
 */
@Configuration
@EnableAsync
@Slf4j
public class FirebaseConfig {

    @Bean
    public PushGateway pushGateway(@Value("${app.firebase.credentials:}") String credentials) {
        return createMessaging(credentials)
                .<PushGateway>map(FcmPushGateway::new)
                .orElseGet(() -> {
                    log.info("FIREBASE_CREDENTIALS absent : notifications push désactivées.");
                    return PushGateway.DISABLED;
                });
    }

    private static Optional<FirebaseMessaging> createMessaging(String credentials) {
        if (credentials == null || credentials.isBlank()) {
            return Optional.empty();
        }
        try (InputStream in = open(credentials.trim())) {
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(in))
                    .build();
            FirebaseApp app = FirebaseApp.getApps().isEmpty()
                    ? FirebaseApp.initializeApp(options)
                    : FirebaseApp.getInstance();
            log.info("Firebase initialisé (projet {}) : notifications push activées.", app.getOptions().getProjectId());
            return Optional.of(FirebaseMessaging.getInstance(app));
        } catch (IOException | IllegalArgumentException e) {
            // Une clé invalide ne doit pas empêcher l'API de démarrer : on désactive seulement le push.
            log.error("FIREBASE_CREDENTIALS invalide, notifications push désactivées : {}", e.getMessage());
            return Optional.empty();
        }
    }

    private static InputStream open(String value) throws IOException {
        if (value.startsWith("{")) {
            return new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8));
        }
        Path path = Path.of(value);
        if (Files.isRegularFile(path)) {
            return Files.newInputStream(path);
        }
        return new ByteArrayInputStream(Base64.getDecoder().decode(value));
    }
}
