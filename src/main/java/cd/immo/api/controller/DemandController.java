package cd.immo.api.controller;

import cd.immo.api.config.OpenApiConfig;
import cd.immo.api.dto.*;
import cd.immo.api.entity.User;
import cd.immo.api.enums.DemandStatus;
import cd.immo.api.enums.PropertyType;
import cd.immo.api.enums.TransactionType;
import cd.immo.api.service.DemandService;
import cd.immo.api.service.ProposalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@Tag(name = "Demandes de biens", description = """
        Une personne qui ne trouve pas son bien (TENANT, BUYER) laisse une demande avec un délai. Un ADMIN la valide,
        puis les agences et propriétaires la voient et proposent une de leurs annonces. Chaque proposition ouvre une
        discussion ; les numéros ne sont partagés que si le demandeur accepte le contact.
        Le tri des listes est fixé par l'API (paramètre `sort` ignoré).""")
public class DemandController {

    private static final String CAN_PUBLISH = "hasAnyRole('ADMIN','AGENCY_OWNER','AGENT','PROPERTY_OWNER')";

    private final DemandService demandService;
    private final ProposalService proposalService;

    // ------------------------------------------------------------ demandes

    @PostMapping("/demands")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(SeekerController.SEEKER)
    @Operation(summary = "Laisser une demande", description = "Créée en PENDING. 5 demandes en cours au maximum par compte.")
    public DemandResponse create(@AuthenticationPrincipal User user, @Valid @RequestBody DemandCreateRequest request) {
        return demandService.create(user, request);
    }

    @GetMapping("/me/demands")
    @PreAuthorize(SeekerController.SEEKER)
    @Operation(summary = "Mes demandes de biens")
    public PageResponse<DemandResponse> mine(@AuthenticationPrincipal User user, @ParameterObject Pageable pageable) {
        return demandService.findMine(user, pageable);
    }

    @GetMapping("/demands")
    @PreAuthorize(CAN_PUBLISH)
    @Operation(summary = "Demandes ouvertes (agences, agents, propriétaires)")
    public PageResponse<DemandResponse> active(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) TransactionType transactionType,
            @RequestParam(required = false) PropertyType propertyType,
            @ParameterObject Pageable pageable) {
        return demandService.findActive(user, city, transactionType, propertyType, pageable);
    }

    @GetMapping("/demands/moderation")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Toutes les demandes (ADMIN)", description = "status=PENDING : file de validation, plus anciennes d'abord.")
    public PageResponse<DemandResponse> moderation(@AuthenticationPrincipal User user,
                                                   @RequestParam(required = false) DemandStatus status,
                                                   @ParameterObject Pageable pageable) {
        return demandService.findForModeration(user, status, pageable);
    }

    @GetMapping("/demands/{id}")
    @Operation(summary = "Consulter une demande", description = "Demandeur, ADMIN, ou annonceur si la demande est ouverte (sinon 404).")
    public DemandResponse get(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return demandService.get(id, user);
    }

    @PatchMapping("/demands/{id}/status")
    @Operation(summary = "Valider, rejeter ou fermer une demande", description = """
            - ADMIN : `PENDING` → `ACTIVE` (le délai commence) ; `PENDING` / `ACTIVE` → `REJECTED` (motif obligatoire)
            - Demandeur : `PENDING` / `ACTIVE` → `CLOSED`""")
    public DemandResponse changeStatus(@AuthenticationPrincipal User user, @PathVariable Long id,
                                       @Valid @RequestBody DemandStatusRequest request) {
        return demandService.changeStatus(id, user, request);
    }

    @PostMapping("/demands/{id}/extend")
    @Operation(summary = "Prolonger ma demande", description = "Demande ouverte ou terminée ; le nouveau délai part d'aujourd'hui.")
    public DemandResponse extend(@AuthenticationPrincipal User user, @PathVariable Long id,
                                 @Valid @RequestBody DemandExtendRequest request) {
        return demandService.extend(id, user, request.deadline());
    }

    // ------------------------------------------------------------ propositions et discussions

    @PostMapping("/demands/{id}/proposals")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CAN_PUBLISH)
    @Operation(summary = "Proposer une de mes annonces", description = "Annonce PUBLISHED, même transaction ; 3 au maximum par demande.")
    public ProposalResponse propose(@AuthenticationPrincipal User user, @PathVariable Long id,
                                    @Valid @RequestBody ProposalCreateRequest request) {
        return proposalService.create(id, user, request);
    }

    @GetMapping("/me/proposals")
    @Operation(summary = "Mes discussions", description = "Propositions reçues (demandeur) ou faites (annonceur).")
    public PageResponse<ProposalResponse> proposals(
            @AuthenticationPrincipal User user,
            @Parameter(description = "Limiter à une demande") @RequestParam(required = false) Long demandId,
            @ParameterObject Pageable pageable) {
        return proposalService.findMine(user, demandId, pageable);
    }

    @GetMapping("/proposals/{id}")
    @Operation(summary = "Consulter une proposition", description = "Demandeur ou annonceur concerné (sinon 404).")
    public ProposalResponse proposal(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return proposalService.get(id, user);
    }

    @PatchMapping("/proposals/{id}/status")
    @Operation(summary = "Accepter ou refuser le contact (demandeur)",
            description = "`ACCEPTED` partage les numéros ; `DECLINED` ferme la discussion, même après un accord.")
    public ProposalResponse answer(@AuthenticationPrincipal User user, @PathVariable Long id,
                                   @Valid @RequestBody ProposalStatusRequest request) {
        return proposalService.answer(id, user, request.status());
    }

    @GetMapping("/proposals/{id}/messages")
    @Operation(summary = "Lire la discussion", description = "Marque les messages comme lus. `after` : seulement les messages suivants.")
    public List<MessageResponse> messages(@AuthenticationPrincipal User user, @PathVariable Long id,
                                          @RequestParam(required = false) Long after) {
        return proposalService.messages(id, user, after);
    }

    @PostMapping("/proposals/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Envoyer un message",
            description = "L'annonceur doit attendre une réponse ou l'accord du demandeur après son premier message.")
    public MessageResponse send(@AuthenticationPrincipal User user, @PathVariable Long id,
                                @Valid @RequestBody MessageRequest request) {
        return proposalService.send(id, user, request.body());
    }
}
