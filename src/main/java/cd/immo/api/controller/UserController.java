package cd.immo.api.controller;

import cd.immo.api.config.OpenApiConfig;
import cd.immo.api.dto.*;
import cd.immo.api.entity.User;
import cd.immo.api.enums.Role;
import cd.immo.api.service.AuthService;
import cd.immo.api.service.UserService;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@Tag(name = "Utilisateurs", description = "Profil de l'utilisateur connecté et administration des comptes")
public class UserController {

    private final UserService userService;
    private final AuthService authService;

    // ------------------------------------------------------------ profil (utilisateur connecté)

    @GetMapping("/me")
    @Operation(summary = "Mon profil")
    public UserResponse me(@AuthenticationPrincipal User user) {
        return userService.getCurrent(user);
    }

    @PutMapping("/me")
    @Operation(summary = "Modifier mon profil", description = "Met à jour le prénom, le nom et le téléphone.")
    public UserResponse updateMe(@AuthenticationPrincipal User user, @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(user, request);
    }

    @PutMapping("/me/complete-profile")
    @Operation(summary = "Compléter mon profil",
            description = "Une seule fois, après une première connexion avec Google : type de compte, nom et téléphone.")
    public UserResponse completeProfile(@AuthenticationPrincipal User user,
                                        @Valid @RequestBody CompleteProfileRequest request) {
        return userService.completeProfile(user, request);
    }

    @PutMapping("/me/password")
    @Operation(summary = "Changer mon mot de passe",
            description = "Ferme toutes les sessions ouvertes (sur tous les appareils) et retourne de nouveaux jetons "
                    + "pour la session courante.")
    public AuthResponse changePassword(@AuthenticationPrincipal User user, @Valid @RequestBody ChangePasswordRequest request) {
        return authService.issueTokens(userService.changePassword(user, request));
    }

    @PostMapping(value = "/me/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Téléverser ma photo de profil",
            description = "Formats acceptés : JPEG, PNG, WebP. Taille maximale : 8 Mo. L'image est redimensionnée à 512 px.")
    public UserResponse uploadPhoto(@AuthenticationPrincipal User user,
                                    @Parameter(description = "Fichier image (champ « file »)")
                                    @RequestParam("file") MultipartFile file) {
        return userService.updateProfilePhoto(user, file);
    }

    @DeleteMapping("/me/photo")
    @Operation(summary = "Supprimer ma photo de profil")
    public UserResponse deletePhoto(@AuthenticationPrincipal User user) {
        return userService.deleteProfilePhoto(user);
    }

    @DeleteMapping("/me")
    @Operation(summary = "Supprimer mon compte",
            description = "Supprime définitivement le compte et ses données associées. Le mot de passe actuel est requis, "
                    + "ou un ID Token Google pour un compte sans mot de passe. "
                    + "Réponse 204 en cas de succès, 401 si la confirmation est incorrecte.")
    public ResponseEntity<Void> deleteMe(@AuthenticationPrincipal User user,
                                         @Valid @RequestBody DeleteAccountRequest request) {
        userService.deleteAccount(user, request);
        return ResponseEntity.noContent().build();
    }

    // ------------------------------------------------------------ administration

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Lister les utilisateurs (ADMIN)",
            description = "Pagination, filtre par rôle et recherche par nom ou e-mail.")
    public PageResponse<UserResponse> list(
            @Parameter(description = "Filtrer par rôle") @RequestParam(required = false) Role role,
            @Parameter(description = "Recherche sur prénom, nom ou e-mail") @RequestParam(required = false) String keyword,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return userService.search(role, keyword, pageable);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Créer un utilisateur (ADMIN)", description = "Permet de créer n'importe quel rôle, y compris ADMIN.")
    public ResponseEntity<UserResponse> create(@Valid @RequestBody RegisterRequest request) {
        UserResponse created = userService.createUserAsAdmin(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Consulter un utilisateur (ADMIN)")
    public UserResponse get(@PathVariable Long id) {
        return userService.getById(id);
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Changer le rôle d'un utilisateur (ADMIN)")
    public UserResponse changeRole(@AuthenticationPrincipal User actor, @PathVariable Long id,
                                   @Valid @RequestBody UpdateRoleRequest request) {
        return userService.changeRole(id, request.role(), actor);
    }

    @PatchMapping("/{id}/enabled")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Activer / désactiver un compte (ADMIN)")
    public UserResponse setEnabled(@AuthenticationPrincipal User actor, @PathVariable Long id,
                                   @Valid @RequestBody UpdateEnabledRequest request) {
        return userService.setEnabled(id, request.enabled(), actor);
    }
}
