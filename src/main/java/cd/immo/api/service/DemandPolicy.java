package cd.immo.api.service;

import cd.immo.api.enums.DemandStatus;
import cd.immo.api.enums.ProposalStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * Règles des demandes de biens et de leurs propositions.
 * <ul>
 *     <li>ADMIN : valider ou rejeter une demande en attente ; rejeter une demande déjà visible.</li>
 *     <li>Demandeur : fermer sa demande en attente ou active, la prolonger tant qu'elle n'est pas fermée ;
 *     accepter ou refuser le contact, y compris après l'avoir accepté.</li>
 * </ul>
 */
public final class DemandPolicy {

    private DemandPolicy() {
    }

    /** @param current statut réel (voir {@code PropertyDemand.effectiveStatus}) */
    public static List<DemandStatus> allowedTransitions(DemandStatus current, boolean isRequester, boolean isAdmin) {
        List<DemandStatus> allowed = new ArrayList<>();
        if (isAdmin && current == DemandStatus.PENDING) {
            allowed.add(DemandStatus.ACTIVE);
        }
        if (isAdmin && (current == DemandStatus.PENDING || current == DemandStatus.ACTIVE)) {
            allowed.add(DemandStatus.REJECTED);
        }
        if (isRequester && (current == DemandStatus.PENDING || current == DemandStatus.ACTIVE)) {
            allowed.add(DemandStatus.CLOSED);
        }
        return List.copyOf(allowed);
    }

    public static boolean canExtend(DemandStatus current, boolean isRequester) {
        return isRequester && (current == DemandStatus.ACTIVE || current == DemandStatus.EXPIRED);
    }

    public static List<ProposalStatus> allowedAnswers(ProposalStatus current, boolean isRequester) {
        if (!isRequester) {
            return List.of();
        }
        return switch (current) {
            case PROPOSED -> List.of(ProposalStatus.ACCEPTED, ProposalStatus.DECLINED);
            case ACCEPTED -> List.of(ProposalStatus.DECLINED);
            case DECLINED -> List.of();
        };
    }

    /**
     * L'annonceur joint un premier message à sa proposition, puis attend que le demandeur réponde ou accepte :
     * le demandeur n'est pas submergé de messages.
     */
    public static boolean canWrite(ProposalStatus status, boolean isRequester, boolean requesterHasWritten) {
        return switch (status) {
            case DECLINED -> false;
            case ACCEPTED -> true;
            case PROPOSED -> isRequester || requesterHasWritten;
        };
    }
}
