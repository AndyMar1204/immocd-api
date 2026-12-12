package cd.immo.api.controller;

import cd.immo.api.config.OpenApiConfig;
import cd.immo.api.dto.*;
import cd.immo.api.entity.User;
import cd.immo.api.enums.PropertyStatus;
import cd.immo.api.service.PropertyPhotoService;
import cd.immo.api.service.PropertyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/properties")
@RequiredArgsConstructor
@Tag(name = "Annonces immobilières", description = "Publication, recherche et modération des annonces de vente et de location")
public class PropertyController {

    private static final String CAN_PUBLISH = "hasAnyRole('ADMIN','AGENCY_OWNER','AGENT','PROPERTY_OWNER')";

    private final PropertyService propertyService;
    private final PropertyPhotoService photoService;

    // ------------------------------------------------------------ public

    @GetMapping
    @Operation(summary = "Rechercher des annonces (public)",
            description = "Retourne uniquement les annonces PUBLISHED. Filtres combinables, pagination et tri "
                    + "(ex. `sort=price,asc`).")
    public PageResponse<PropertyResponse> search(
            @ParameterObject PropertySearchCriteria criteria,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return propertyService.search(criteria, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une annonce (public)",
            description = "Les annonces PENDING ou REJECTED ne sont visibles que par leur propriétaire et les administrateurs "
                    + "(sinon 404). Envoyer le jeton JWT si disponible.")
    public PropertyResponse get(@PathVariable Long id, @AuthenticationPrincipal User viewer) {
        return propertyService.getById(id, viewer);
    }

    // ------------------------------------------------------------ utilisateur connecté

    @GetMapping("/me")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Mes annonces", description = "Annonces dont je suis propriétaire, tous statuts confondus.")
    public PageResponse<PropertyResponse> mine(
            @AuthenticationPrincipal User user,
            @Parameter(description = "Filtrer par statut") @RequestParam(required = false) PropertyStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return propertyService.findMine(user, status, pageable);
    }

    @PostMapping
    @PreAuthorize(CAN_PUBLISH)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Publier une annonce",
            description = "Réservé à ADMIN, AGENCY_OWNER, AGENT et PROPERTY_OWNER. L'annonce est créée avec le statut "
                    + "PENDING (publiée directement si l'auteur est ADMIN).")
    public ResponseEntity<PropertyResponse> create(@AuthenticationPrincipal User user,
                                                   @Valid @RequestBody PropertyRequest request) {
        PropertyResponse created = propertyService.create(request, user);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize(CAN_PUBLISH)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Modifier une annonce",
            description = "Propriétaire ou ADMIN. Une annonce REJECTED corrigée par son propriétaire repasse en PENDING. "
                    + "Une annonce SOLD ou RENTED n'est plus modifiable.")
    public PropertyResponse update(@AuthenticationPrincipal User user, @PathVariable Long id,
                                   @Valid @RequestBody PropertyRequest request) {
        return propertyService.update(id, request, user);
    }

    @PostMapping(value = "/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CAN_PUBLISH)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Ajouter des photos à une annonce",
            description = "Propriétaire ou ADMIN. Un ou plusieurs fichiers dans le champ « files » (JPEG, PNG ou WebP, "
                    + "8 Mo maximum chacun, 10 photos par annonce). Les images sont redimensionnées (1600 px), "
                    + "converties en JPEG sans métadonnées, et une vignette de 400 px est créée.")
    public PropertyResponse addPhotos(@AuthenticationPrincipal User user, @PathVariable Long id,
                                      @Parameter(description = "Fichiers image (champ « files », répétable)")
                                      @RequestPart("files") List<MultipartFile> files) {
        return photoService.addPhotos(id, user, files);
    }

    @DeleteMapping("/{id}/photos/{photoId}")
    @PreAuthorize(CAN_PUBLISH)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Supprimer une photo d'une annonce", description = "Propriétaire ou ADMIN.")
    public PropertyResponse deletePhoto(@AuthenticationPrincipal User user, @PathVariable Long id,
                                        @PathVariable Long photoId) {
        return photoService.removePhoto(id, user, photoId);
    }

    @PutMapping("/{id}/photos/order")
    @PreAuthorize(CAN_PUBLISH)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Réordonner les photos", description = "La première photo de la liste devient la couverture.")
    public PropertyResponse reorderPhotos(@AuthenticationPrincipal User user, @PathVariable Long id,
                                          @Valid @RequestBody PhotoOrderRequest request) {
        return photoService.reorder(id, user, request.photoIds());
    }

    // ------------------------------------------------------------ anciennes routes photos (compatibilité)

    @Deprecated
    @PostMapping(value = "photo/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CAN_PUBLISH)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Téléverser une photo (obsolète)", deprecated = true,
            description = "Utiliser POST /api/properties/{id}/photos. Au-delà de 10 photos : 409 PHOTO_LIMIT_REACHED.")
    public PropertyResponse addPhotoLegacy(@AuthenticationPrincipal User user, @PathVariable Long id,
                                           @RequestParam("file") MultipartFile file) {
        return photoService.addPhotos(id, user, List.of(file));
    }

    @Deprecated
    @DeleteMapping("/{id}/photos")
    @PreAuthorize(CAN_PUBLISH)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Supprimer une photo par URL (obsolète)", deprecated = true,
            description = "Utiliser DELETE /api/properties/{id}/photos/{photoId}.")
    public PropertyResponse deletePhotoByUrl(@AuthenticationPrincipal User user, @PathVariable Long id,
                                             @RequestParam("url") String url) {
        return photoService.removePhotoByUrl(id, user, url);
    }

    @Deprecated
    @DeleteMapping("/delete/{id}/{fileName}")
    @PreAuthorize(CAN_PUBLISH)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Supprimer une photo par nom de fichier (obsolète)", deprecated = true,
            description = "Utiliser DELETE /api/properties/{id}/photos/{photoId}.")
    public PropertyResponse deletePhotoLegacy(@AuthenticationPrincipal User user, @PathVariable Long id,
                                              @PathVariable String fileName) {
        return photoService.removePhotoByUrl(id, user, fileName);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize(CAN_PUBLISH)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "Changer le statut d'une annonce",
            description = """
                    Transitions autorisées :
                    - `PENDING` → `PUBLISHED` / `REJECTED` (ADMIN uniquement ; motif obligatoire pour un rejet)
                    - `PUBLISHED` → `RESERVED` / `SOLD` / `RENTED` (propriétaire ou ADMIN) ou `REJECTED` (ADMIN)
                    - `RESERVED` → `PUBLISHED` / `SOLD` / `RENTED`
                    - `REJECTED` → `PENDING` (resoumission par le propriétaire)

                    `SOLD` n'est valable que pour une annonce de vente, `RENTED` que pour une location.""")
    public PropertyResponse changeStatus(@AuthenticationPrincipal User user, @PathVariable Long id,
                                         @Valid @RequestBody PropertyStatusRequest request) {
        return propertyService.changeStatus(id, request, user);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(CAN_PUBLISH)
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une annonce",
            description = "Propriétaire ou ADMIN. Seul un ADMIN peut supprimer une annonce vendue ou louée.")
    public void delete(@AuthenticationPrincipal User user, @PathVariable Long id) {
        propertyService.delete(id, user);
    }

    // ------------------------------------------------------------ administration

    @GetMapping("/moderation")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
    @Operation(summary = "File de modération / vue administrateur (ADMIN)",
            description = "Toutes les annonces, filtrables par statut. Utiliser `status=PENDING` pour la file de modération.")
    public PageResponse<PropertyResponse> moderation(
            @Parameter(description = "Filtrer par statut (tous si absent)") @RequestParam(required = false) PropertyStatus status,
            @ParameterObject PropertySearchCriteria criteria,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.ASC) Pageable pageable) {
        return propertyService.findForModeration(status, criteria, pageable);
    }
}
