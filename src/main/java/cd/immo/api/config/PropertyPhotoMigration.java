package cd.immo.api.config;

import cd.immo.api.entity.Property;
import cd.immo.api.entity.PropertyPhoto;
import cd.immo.api.repository.PropertyRepository;
import cd.immo.api.storage.ImageService;
import cd.immo.api.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Migration ponctuelle (lot 2) : déplace les photos stockées dans l'ancienne colonne property_photo_urls
 * vers la table property_photos, en créant une vignette quand le fichier est présent sur le disque.
 * Idempotente : une annonce dont l'ancienne liste est vide est ignorée. À retirer après le passage à Flyway.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
@Slf4j
public class PropertyPhotoMigration implements ApplicationRunner {

    private static final int BATCH = 100;
    private static final int THUMBNAIL_SIZE = 400;

    private final PropertyRepository propertyRepository;
    private final StorageService storage;
    private final ImageService imageService;
    private final TransactionTemplate transactionTemplate;

    @Override
    @SuppressWarnings("deprecation")
    public void run(ApplicationArguments args) {
        int migrated = 0;
        int page = 0;
        boolean more = true;
        while (more) {
            int current = page;
            Integer[] result = transactionTemplate.execute(status -> {
                Page<Property> properties = propertyRepository.findAll(PageRequest.of(current, BATCH, Sort.by("id")));
                int count = 0;
                for (Property property : properties) {
                    List<String> legacy = property.getLegacyPhotoUrls();
                    if (legacy == null || legacy.isEmpty()) {
                        continue;
                    }
                    for (String url : legacy) {
                        StorageService.keyFromUrl(url).ifPresent(key -> property.addPhoto(toPhoto(property, key)));
                    }
                    property.setLegacyPhotoUrls(new ArrayList<>());
                    count++;
                }
                return new Integer[]{count, properties.hasNext() ? 1 : 0};
            });
            migrated += result[0];
            more = result[1] == 1;
            page++;
        }
        if (migrated > 0) {
            log.info("Photos de {} annonce(s) migrées vers la table property_photos.", migrated);
        }
    }

    private PropertyPhoto toPhoto(Property property, String key) {
        PropertyPhoto.PropertyPhotoBuilder photo = PropertyPhoto.builder().storageKey(key).thumbnailKey(key);
        storage.read(key).ifPresent(bytes -> {
            try {
                ImageService.ProcessedImage thumb = imageService.thumbnailOf(bytes, THUMBNAIL_SIZE);
                String thumbKey = "properties/" + property.getId() + "/" + key.replaceAll("[^A-Za-z0-9._-]", "_")
                        .replaceAll("\\.[A-Za-z]+$", "") + "-sm" + ImageService.ProcessedImage.EXTENSION;
                storage.save(thumbKey, thumb.thumbnail());
                photo.thumbnailKey(thumbKey).width(thumb.width()).height(thumb.height());
            } catch (Exception e) {
                log.warn("Vignette non créée pour {} : {}", key, e.getMessage());
            }
        });
        return photo.build();
    }
}
