package cd.immo.api.service;

import cd.immo.api.dto.PropertyResponse;
import cd.immo.api.entity.Property;
import cd.immo.api.entity.PropertyPhoto;
import cd.immo.api.entity.User;
import cd.immo.api.exception.BadRequestException;
import cd.immo.api.exception.ConflictException;
import cd.immo.api.exception.ResourceNotFoundException;
import cd.immo.api.mapper.EntityMapper;
import cd.immo.api.storage.ImageService;
import cd.immo.api.storage.ImageService.ProcessedImage;
import cd.immo.api.storage.StorageService;
import cd.immo.api.storage.TransactionalFiles;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Photos des annonces : ajout (redimensionnées + vignette), suppression, réordonnancement. */
@Service
@RequiredArgsConstructor
@Transactional
public class PropertyPhotoService {

    static final int MAIN_SIZE = 1600;
    static final int THUMBNAIL_SIZE = 400;

    private final PropertyService propertyService;
    private final ImageService imageService;
    private final StorageService storage;
    private final EntityMapper mapper;

    /**
     * Ajoute une ou plusieurs photos. Refuse l'envoi entier (409) s'il ferait dépasser {@link Property#MAX_PHOTOS} ;
     * si l'une des images est invalide, aucune n'est enregistrée (les fichiers déjà écrits sont supprimés).
     */
    public PropertyResponse addPhotos(Long propertyId, User user, List<MultipartFile> files) {
        List<MultipartFile> uploads = files == null ? List.of() : files.stream().filter(Objects::nonNull).toList();
        if (uploads.isEmpty()) {
            throw new BadRequestException("INVALID_FILE", "Aucun fichier reçu (champ « files »).");
        }
        Property property = propertyService.findEditable(propertyId, user);
        int remaining = Property.MAX_PHOTOS - property.getPhotos().size();
        if (uploads.size() > remaining) {
            throw new ConflictException("PHOTO_LIMIT_REACHED", "Une annonce accepte " + Property.MAX_PHOTOS
                    + " photos au maximum : vous pouvez encore en ajouter " + Math.max(remaining, 0) + ".");
        }
        for (MultipartFile file : uploads) {
            ProcessedImage image = imageService.process(file, MAIN_SIZE, THUMBNAIL_SIZE);
            String base = "properties/" + property.getId() + "/" + UUID.randomUUID();
            String mainKey = base + "-lg" + ProcessedImage.EXTENSION;
            String thumbKey = base + "-sm" + ProcessedImage.EXTENSION;
            storage.save(mainKey, image.content());
            TransactionalFiles.deleteOnRollback(storage, List.of(mainKey));
            storage.save(thumbKey, image.thumbnail());
            TransactionalFiles.deleteOnRollback(storage, List.of(thumbKey));
            property.addPhoto(PropertyPhoto.builder()
                    .storageKey(mainKey)
                    .thumbnailKey(thumbKey)
                    .width(image.width())
                    .height(image.height())
                    .build());
        }
        return mapper.toPropertyResponse(property);
    }

    public PropertyResponse removePhoto(Long propertyId, User user, Long photoId) {
        Property property = propertyService.findEditable(propertyId, user);
        PropertyPhoto photo = property.getPhotos().stream()
                .filter(ph -> ph.getId().equals(photoId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Photo", photoId));
        return remove(property, photo);
    }

    /** Compatibilité : suppression par URL (/files/…) ou par nom de fichier. */
    public PropertyResponse removePhotoByUrl(Long propertyId, User user, String url) {
        Property property = propertyService.findEditable(propertyId, user);
        String key = StorageService.keyFromUrl(url).orElse(url);
        PropertyPhoto photo = property.getPhotos().stream()
                .filter(ph -> matches(ph.getStorageKey(), key) || matches(ph.getThumbnailKey(), key))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Photo", url));
        return remove(property, photo);
    }

    /** Réordonne : la liste doit contenir exactement les identifiants des photos de l'annonce. */
    public PropertyResponse reorder(Long propertyId, User user, List<Long> photoIds) {
        Property property = propertyService.findEditable(propertyId, user);
        Map<Long, PropertyPhoto> byId = property.getPhotos().stream()
                .collect(Collectors.toMap(PropertyPhoto::getId, Function.identity()));
        if (photoIds.size() != byId.size() || !byId.keySet().equals(new HashSet<>(photoIds))) {
            throw new BadRequestException("INVALID_PHOTO_ORDER",
                    "La liste doit contenir une seule fois chacune des " + byId.size() + " photos de l'annonce.");
        }
        for (int i = 0; i < photoIds.size(); i++) {
            byId.get(photoIds.get(i)).setPosition(i);
        }
        property.getPhotos().sort(Comparator.comparingInt(PropertyPhoto::getPosition));
        return mapper.toPropertyResponse(property);
    }

    private PropertyResponse remove(Property property, PropertyPhoto photo) {
        property.removePhoto(photo);
        TransactionalFiles.deleteAfterCommit(storage, List.of(photo.getStorageKey(), photo.getThumbnailKey()));
        return mapper.toPropertyResponse(property);
    }

    private static boolean matches(String storedKey, String requested) {
        return storedKey.equals(requested) || storedKey.endsWith("/" + requested);
    }
}
