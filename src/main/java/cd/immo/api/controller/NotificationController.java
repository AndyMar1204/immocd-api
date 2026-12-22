package cd.immo.api.controller;

import cd.immo.api.config.OpenApiConfig;
import cd.immo.api.dto.DeviceTokenRequest;
import cd.immo.api.dto.NotificationResponse;
import cd.immo.api.dto.PageResponse;
import cd.immo.api.dto.UnreadCountResponse;
import cd.immo.api.entity.User;
import cd.immo.api.service.DeviceTokenService;
import cd.immo.api.service.NotificationService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@Tag(name = "Notifications", description = """
        Notifications de l'utilisateur connecté (tous rôles) : demandes et réponses de visite, modération des
        annonces, nouvelles annonces correspondant à une recherche enregistrée. `link` est la route de
        l'application à ouvrir.""")
public class NotificationController {

    private final NotificationService notificationService;
    private final DeviceTokenService deviceTokenService;

    @GetMapping("/notifications")
    @Operation(summary = "Mes notifications", description = "Les plus récentes d'abord.")
    public PageResponse<NotificationResponse> list(
            @AuthenticationPrincipal User user,
            @Parameter(description = "Uniquement les non lues") @RequestParam(defaultValue = "false") boolean unreadOnly,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return notificationService.list(user, unreadOnly, pageable);
    }

    @GetMapping("/notifications/unread-count")
    @Operation(summary = "Nombre de notifications non lues", description = "Pour le badge de la cloche.")
    public UnreadCountResponse unreadCount(@AuthenticationPrincipal User user) {
        return notificationService.unreadCount(user);
    }

    @PatchMapping("/notifications/{id}/read")
    @Operation(summary = "Marquer une notification comme lue", description = "Idempotent.")
    public NotificationResponse markRead(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return notificationService.markRead(user, id);
    }

    @PostMapping("/notifications/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Tout marquer comme lu")
    public void markAllRead(@AuthenticationPrincipal User user) {
        notificationService.markAllRead(user);
    }

    @DeleteMapping("/notifications/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une notification")
    public void delete(@AuthenticationPrincipal User user, @PathVariable Long id) {
        notificationService.delete(user, id);
    }

    // ------------------------------------------------------------ appareils (push Firebase)

    @PutMapping("/devices")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Enregistrer cet appareil pour les notifications push",
            description = "Jeton Firebase Cloud Messaging. À appeler à chaque lancement de l'application (idempotent).")
    public void registerDevice(@AuthenticationPrincipal User user, @Valid @RequestBody DeviceTokenRequest request) {
        deviceTokenService.register(user, request);
    }

    @PostMapping("/devices/unregister")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Désinscrire cet appareil (déconnexion)", description = "Idempotent.")
    public void unregisterDevice(@AuthenticationPrincipal User user, @Valid @RequestBody DeviceTokenRequest request) {
        deviceTokenService.unregister(user, request.token());
    }
}
