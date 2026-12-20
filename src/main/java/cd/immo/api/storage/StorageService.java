package cd.immo.api.storage;

import java.util.Optional;

/**
 * Stockage des fichiers téléversés, adressés par une clé relative (ex. {@code properties/property-12-uuid.jpg}).
 * Implémentation actuelle : disque local ({@link LocalStorageService}). Pour passer à S3, MinIO ou Cloudflare R2,
 * il suffit d'ajouter une implémentation de cette interface : les services ne manipulent que des clés.
 */
public interface StorageService {

    /** Préfixe des URL publiques servies par l'API (voir WebConfig). */
    String URL_PREFIX = "/files/";

    /** Enregistre le contenu sous cette clé (écrase un fichier existant). */
    void save(String key, byte[] content);

    /** Lit un fichier ; vide s'il n'existe pas ou si la clé est invalide. */
    Optional<byte[]> read(String key);

    /** Supprime sans lever d'erreur (fichier absent, clé invalide). */
    void deleteQuietly(String key);

    /** URL publique relative : {@code /files/<clé>}. */
    default String url(String key) {
        return key == null ? null : URL_PREFIX + key;
    }

    /** Clé correspondant à une URL publique ({@code /files/<clé>}), ou vide si l'URL n'en est pas une. */
    static Optional<String> keyFromUrl(String url) {
        if (url == null || !url.startsWith(URL_PREFIX) || url.length() == URL_PREFIX.length()) {
            return Optional.empty();
        }
        return Optional.of(url.substring(URL_PREFIX.length()));
    }
    /**
     * Clé correspondant à une URL produite par ce stockage ({@link #url}) ou à une ancienne URL locale
     * ({@code /files/<clé>}) ; vide si l'URL ne correspond à aucun des deux.
     */
    default Optional<String> keyOf(String url) {
        String prefix = url("");
        if (url != null && prefix != null && !prefix.equals(URL_PREFIX) && url.startsWith(prefix) && url.length() > prefix.length()) {
            return Optional.of(url.substring(prefix.length()));
        }
        return keyFromUrl(url);
    }
}
