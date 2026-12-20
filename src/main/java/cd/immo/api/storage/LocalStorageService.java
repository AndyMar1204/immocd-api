package cd.immo.api.storage;

import cd.immo.api.config.AppProperties;
import cd.immo.api.exception.FileStorageException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/** Stockage sur le disque du serveur, dans app.upload.dir. */
@Service
@Slf4j
@ConditionalOnProperty(name = "app.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    private final Path root;

    public LocalStorageService(AppProperties props) {
        this.root = Paths.get(props.upload() != null && props.upload().dir() != null ? props.upload().dir() : "uploads")
                .toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new FileStorageException("Impossible de créer le dossier de stockage : " + root);
        }
    }

    @Override
    public void save(String key, byte[] content) {
        Path target = resolve(key).orElseThrow(() -> new FileStorageException("Clé de fichier invalide."));
        try {
            Files.createDirectories(target.getParent());
            // Écriture dans un fichier temporaire puis déplacement : jamais de fichier à moitié écrit servi au public.
            Path tmp = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
            Files.write(tmp, content);
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new FileStorageException("Échec de l'enregistrement du fichier.");
        }
    }

    @Override
    public Optional<byte[]> read(String key) {
        return resolve(key).filter(Files::isRegularFile).flatMap(path -> {
            try {
                return Optional.of(Files.readAllBytes(path));
            } catch (IOException e) {
                log.warn("Lecture impossible : {}", path, e);
                return Optional.empty();
            }
        });
    }

    @Override
    public void deleteQuietly(String key) {
        resolve(key).ifPresent(path -> {
            try {
                Files.deleteIfExists(path);
            } catch (IOException e) {
                log.warn("Impossible de supprimer {}", path, e);
            }
        });
    }

    /** Résout une clé sous la racine ; refuse toute clé qui en sortirait (« ../ », chemin absolu). */
    Optional<Path> resolve(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        Path path = root.resolve(key).normalize();
        return path.startsWith(root) && !path.equals(root) ? Optional.of(path) : Optional.empty();
    }
}
