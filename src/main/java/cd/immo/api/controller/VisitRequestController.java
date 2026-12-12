package cd.immo.api.controller;

import cd.immo.api.config.OpenApiConfig;
import cd.immo.api.dto.*;
import cd.immo.api.entity.User;
import cd.immo.api.enums.VisitRequestStatus;
import cd.immo.api.service.VisitRequestService;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@Tag(name = "Demandes de visite", description = """
        Un locataire (TENANT) demande la visite d'un bien en location, un acheteur (BUYER) d'un bien en vente.
        Le propriétaire de l'annonce (ou un ADMIN) accepte ou refuse ; le téléphone du propriétaire n'est
        communiqué au demandeur qu'après acceptation. Chaque réponse indique `allowedTransitions`.""")
public class VisitRequestController {

    private static final String CAN_PUBLISH = "hasAnyRole('ADMIN','AGENCY_OWNER','AGENT','PROPERTY_OWNER')";

    private final VisitRequestService visitRequestService;

    @PostMapping("/properties/{propertyId}/visit-requests")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(SeekerController.SEEKER)
    @Operation(summary = "Demander une visite",
            description = "Annonce PUBLISHED uniquement. Une seule demande en cours (PENDING ou ACCEPTED) par bien.")
    public VisitRequestResponse create(@AuthenticationPrincipal User user, @PathVariable Long propertyId,
                                       @Valid @RequestBody VisitRequestCreateRequest request) {
        return visitRequestService.create(user, propertyId, request);
    }

    @GetMapping("/me/visit-requests")
    @PreAuthorize(SeekerController.SEEKER)
    @Operation(summary = "Mes demandes de visite (locataire / acheteur)")
    public PageResponse<VisitRequestResponse> mine(
            @AuthenticationPrincipal User user,
            @Parameter(description = "Filtrer par statut") @RequestParam(required = false) VisitRequestStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return visitRequestService.findMine(user, status, pageable);
    }

    @GetMapping("/me/received-visit-requests")
    @PreAuthorize(CAN_PUBLISH)
    @Operation(summary = "Demandes de visite reçues (propriétaire)",
            description = "Demandes portant sur mes annonces ; un ADMIN voit toutes les demandes.")
    public PageResponse<VisitRequestResponse> received(
            @AuthenticationPrincipal User user,
            @Parameter(description = "Filtrer par statut") @RequestParam(required = false) VisitRequestStatus status,
            @Parameter(description = "Filtrer par annonce") @RequestParam(required = false) Long propertyId,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return visitRequestService.findReceived(user, status, propertyId, pageable);
    }

    @GetMapping("/visit-requests/{id}")
    @Operation(summary = "Consulter une demande de visite", description = "Demandeur, propriétaire de l'annonce ou ADMIN (sinon 404).")
    public VisitRequestResponse get(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return visitRequestService.get(id, user);
    }

    @PatchMapping("/visit-requests/{id}/status")
    @Operation(summary = "Répondre à une demande ou l'annuler",
            description = """
                    - Propriétaire / ADMIN : `PENDING` → `ACCEPTED` (date `confirmedAt` facultative) ou `DECLINED` ;
                      `ACCEPTED` → `COMPLETED` ou `CANCELLED`
                    - Demandeur : `PENDING` / `ACCEPTED` → `CANCELLED`""")
    public VisitRequestResponse changeStatus(@AuthenticationPrincipal User user, @PathVariable Long id,
                                             @Valid @RequestBody VisitRequestStatusRequest request) {
        return visitRequestService.changeStatus(id, user, request);
    }
}
