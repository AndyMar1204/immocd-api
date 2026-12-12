package cd.immo.api.storage;

import cd.immo.api.exception.BadRequestException;
import jakarta.annotation.PostConstruct;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Set;

/**
 * Validation et normalisation des images téléversées.
 * <ul>
 *     <li>formats acceptés : JPEG, PNG, WebP (vérification des octets magiques, pas seulement du Content-Type) ;</li>
 *     <li>refus des images de plus de {@value #MAX_PIXELS} pixels (protection contre les « bombes » de décompression) ;</li>
 *     <li>rotation selon l'orientation EXIF, transparence remplacée par du blanc ;</li>
 *     <li>ré-encodage en JPEG : supprime les métadonnées (dont la position GPS du téléphone) et réduit le poids.</li>
 * </ul>
 */
@Service
public class ImageService {

    static final long MAX_PIXELS = 30_000_000L;
    private static final Set<String> ACCEPTED = Set.of("image/jpeg", "image/png", "image/webp");
    private static final double JPEG_QUALITY = 0.82;

    /**
     * Dans un JAR exécutable Spring Boot, ImageIO ne découvre pas toujours seul les lecteurs fournis par
     * les dépendances (WebP) : on force la recherche au démarrage.
     */
    @PostConstruct
    void registerImageReaders() {
        ImageIO.scanForPlugins();
    }

    /** Image normalisée en JPEG, avec sa vignette éventuelle. */
    public record ProcessedImage(byte[] content, int width, int height, byte[] thumbnail) {
        public static final String EXTENSION = ".jpg";
    }

    /**
     * @param maxSize   plus grand côté de l'image principale (jamais agrandie)
     * @param thumbSize plus grand côté de la vignette, ou {@code null} pour ne pas en produire
     */
    public ProcessedImage process(MultipartFile file, int maxSize, Integer thumbSize) {
        byte[] bytes = readValidated(file);
        try {
            BufferedImage source = flatten(Thumbnails.of(new ByteArrayInputStream(bytes))
                    .scale(1.0)
                    .useExifOrientation(true)
                    .asBufferedImage());
            BufferedImage main = fit(source, maxSize);
            byte[] thumbnail = thumbSize == null ? null : toJpeg(fit(main, thumbSize));
            return new ProcessedImage(toJpeg(main), main.getWidth(), main.getHeight(), thumbnail);
        } catch (IOException | IllegalArgumentException e) {
            throw invalid("Le fichier n'a pas pu être lu comme une image.");
        }
    }

    /** Lit une image déjà stockée (migration) et en produit une vignette JPEG. */
    public ProcessedImage thumbnailOf(byte[] bytes, int thumbSize) throws IOException {
        BufferedImage source = flatten(Thumbnails.of(new ByteArrayInputStream(bytes)).scale(1.0).asBufferedImage());
        return new ProcessedImage(null, source.getWidth(), source.getHeight(), toJpeg(fit(source, thumbSize)));
    }

    // ------------------------------------------------------------------ validation

    private byte[] readValidated(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw invalid("Le fichier est vide.");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ACCEPTED.contains(contentType)) {
            throw invalid("Format non supporté : utilisez JPEG, PNG ou WebP.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw invalid("Le fichier n'a pas pu être lu.");
        }
        if (!matchesSignature(contentType, bytes)) {
            throw invalid("Le contenu du fichier ne correspond pas à une image valide.");
        }
        checkDimensions(bytes);
        return bytes;
    }

    /** Lit seulement l'en-tête pour connaître les dimensions, sans décoder l'image. */
    private void checkDimensions(byte[] bytes) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw invalid("Format d'image non reconnu.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels > MAX_PIXELS) {
                    throw new BadRequestException("IMAGE_TOO_LARGE",
                            "Image trop grande (" + pixels / 1_000_000 + " mégapixels, 30 maximum). Réduisez sa taille.");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw invalid("Le fichier n'a pas pu être lu comme une image.");
        }
    }

    static boolean matchesSignature(String contentType, byte[] h) {
        return switch (contentType) {
            case "image/jpeg" -> h.length >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF;
            case "image/png" -> h.length >= 4 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G';
            case "image/webp" -> h.length >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                    && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';
            default -> false;
        };
    }

    // ------------------------------------------------------------------ transformation

    /** Copie l'image sur un fond blanc opaque (le JPEG ne gère pas la transparence). */
    private static BufferedImage flatten(BufferedImage image) {
        if (image.getType() == BufferedImage.TYPE_INT_RGB) {
            return image;
        }
        BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, image.getWidth(), image.getHeight());
            g.drawImage(image, 0, 0, null);
        } finally {
            g.dispose();
        }
        return rgb;
    }

    /** Réduit l'image pour que son plus grand côté tienne dans maxSize ; ne l'agrandit jamais. */
    private static BufferedImage fit(BufferedImage image, int maxSize) throws IOException {
        if (Math.max(image.getWidth(), image.getHeight()) <= maxSize) {
            return image;
        }
        return Thumbnails.of(image).size(maxSize, maxSize).keepAspectRatio(true).asBufferedImage();
    }

    private static byte[] toJpeg(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Thumbnails.of(image).scale(1.0).outputFormat("jpg").outputQuality(JPEG_QUALITY).toOutputStream(out);
        return out.toByteArray();
    }

    private static BadRequestException invalid(String message) {
        return new BadRequestException("INVALID_FILE", message);
    }
}
