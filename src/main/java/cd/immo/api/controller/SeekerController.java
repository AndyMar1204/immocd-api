package cd.immo.api.controller;

import cd.immo.api.config.OpenApiConfig;
import cd.immo.api.dto.*;
import cd.immo.api.entity.User;
import cd.immo.api.service.FavoriteService;
import cd.immo.api.service.SavedSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Espace locataire / acheteur : favoris et recherches enregistrées. */
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
@PreAuthorize(SeekerController.SEEKER)
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@Tag(name = "Espace locataire / acheteur", description = "Favoris et recherches enregistrées (rôles TENANT et BUYER)")
public class SeekerController {

    static final String SEEKER = "hasAnyRole('TENANT','BUYER')";

    private final FavoriteService favoriteService;
    private final SavedSearchService savedSearchService;

    // ------------------------------------------------------------ favoris

    @GetMapping("/favorites")
    @Operation(summary = "Mes favoris", description = "Annonces en favori encore visibles (publiées, réservées, vendues ou louées).")
    public PageResponse<PropertyResponse> favorites(
            @AuthenticationPrincipal User user,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return favoriteService.list(user, pageable);
    }

    @GetMapping("/favorites/ids")
    @Operation(summary = "Identifiants de mes favoris", description = "Pour marquer les annonces en favori dans les listes.")
    public List<Long> favoriteIds(@AuthenticationPrincipal User user) {
        return favoriteService.propertyIds(user);
    }

    @PutMapping("/favorites/{propertyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Ajouter une annonce aux favoris", description = "Idempotent.")
    public void addFavorite(@AuthenticationPrincipal User user, @PathVariable Long propertyId) {
        favoriteService.add(user, propertyId);
    }

    @DeleteMapping("/favorites/{propertyId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Retirer une annonce des favoris", description = "Idempotent.")
    public void removeFavorite(@AuthenticationPrincipal User user, @PathVariable Long propertyId) {
        favoriteService.remove(user, propertyId);
    }

    // ------------------------------------------------------------ recherches enregistrées

    @GetMapping("/saved-searches")
    @Operation(summary = "Mes recherches enregistrées",
            description = "Chaque recherche indique `newCount` : annonces mises en ligne depuis la dernière consultation.")
    public List<SavedSearchResponse> savedSearches(@AuthenticationPrincipal User user) {
        return savedSearchService.list(user);
    }

    @PostMapping("/saved-searches")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Enregistrer une recherche", description = "10 recherches maximum par compte.")
    public SavedSearchResponse createSavedSearch(@AuthenticationPrincipal User user,
                                                 @Valid @RequestBody SavedSearchRequest request) {
        return savedSearchService.create(user, request);
    }

    @GetMapping("/saved-searches/{id}/results")
    @Operation(summary = "Résultats d'une recherche enregistrée", description = "Remet son compteur `newCount` à zéro.")
    public PageResponse<PropertyResponse> savedSearchResults(
            @AuthenticationPrincipal User user, @PathVariable Long id,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return savedSearchService.results(user, id, pageable);
    }

    @DeleteMapping("/saved-searches/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une recherche enregistrée")
    public void deleteSavedSearch(@AuthenticationPrincipal User user, @PathVariable Long id) {
        savedSearchService.delete(user, id);
    }
}
