package cd.immo.api.storage;


import cd.immo.api.exception.FileStorageException;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.net.URI;
import java.util.Optional;

/**
 * Stockage objet compatible S3 : Cloudflare R2, AWS S3, Supabase Storage, MinIO…
 * Activé par {@code app.storage.type=s3}. Les fichiers survivent aux déploiements et redémarrages,
 * contrairement au disque du conteneur.
 */
@Service
@ConditionalOnProperty(name = "app.storage.type", havingValue = "s3")
@Slf4j
public class S3StorageService implements StorageService {

    /** Les clés contiennent un UUID et ne sont jamais réécrites : cache navigateur d'un an. */
    private static final String CACHE_CONTROL = "public, max-age=31536000, immutable";

    private final S3Client client;
    private final String bucket;
    private final String publicBaseUrl;

    public S3StorageService(@Value("${app.storage.s3.endpoint}") String endpoint,
                            @Value("${app.storage.s3.region:auto}") String region,
                            @Value("${app.storage.s3.bucket}") String bucket,
                            @Value("${app.storage.s3.access-key}") String accessKey,
                            @Value("${app.storage.s3.secret-key}") String secretKey,
                            @Value("${app.storage.s3.public-base-url}") String publicBaseUrl) {
        this.bucket = bucket;
        this.publicBaseUrl = publicBaseUrl.endsWith("/") ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1) : publicBaseUrl;
        this.client = S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                .forcePathStyle(true)
                // Les sommes de contrôle ajoutées par défaut depuis le SDK 2.30 ne sont pas acceptées
                // par tous les services compatibles S3 : on ne les envoie que lorsqu'elles sont exigées.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .build();
        log.info("Stockage des fichiers : bucket S3 « {} » ({})", bucket, endpoint);
    }

    @Override
    public void save(String key, byte[] content) {
        try {
            client.putObject(b -> b.bucket(bucket).key(key).contentType(contentType(key)).cacheControl(CACHE_CONTROL),
                    RequestBody.fromBytes(content));
        } catch (SdkException e) {
            log.error("Échec de l'envoi de {} vers le bucket {}", key, bucket, e);
            throw new FileStorageException("Échec de l'enregistrement du fichier.");
        }
    }

    @Override
    public Optional<byte[]> read(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(client.getObjectAsBytes(b -> b.bucket(bucket).key(key)).asByteArray());
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        } catch (SdkException e) {
            log.warn("Lecture impossible de {} : {}", key, e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void deleteQuietly(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        try {
            client.deleteObject(b -> b.bucket(bucket).key(key));
        } catch (SdkException e) {
            log.warn("Impossible de supprimer {} : {}", key, e.getMessage());
        }
    }

    /** URL publique absolue, ex. https://pub-xxxx.r2.dev/properties/12/abc-lg.jpg */
    @Override
    public String url(String key) {
        return key == null ? null : publicBaseUrl + "/" + key;
    }

    @PreDestroy
    void close() {
        client.close();
    }

    private static String contentType(String key) {
        String k = key.toLowerCase();
        if (k.endsWith(".png")) {
            return "image/png";
        }
        if (k.endsWith(".webp")) {
            return "image/webp";
        }
        return "image/jpeg";
    }
}
