package cd.immo.api.service;

import cd.immo.api.enums.VisitRequestStatus;

import java.util.ArrayList;
import java.util.List;

import static cd.immo.api.enums.VisitRequestStatus.*;

/**
 * Règles de transition des demandes de visite.
 * <ul>
 *     <li>Demandeur : annuler une demande en attente ou acceptée.</li>
 *     <li>Propriétaire de l'annonce ou ADMIN : accepter ou refuser une demande en attente ;
 *     marquer une visite acceptée comme effectuée, ou l'annuler.</li>
 * </ul>
 */
public final class VisitRequestPolicy {

    private VisitRequestPolicy() {
    }

    public static List<VisitRequestStatus> allowedTransitions(VisitRequestStatus current,
                                                              boolean isRequester, boolean isOwnerOrAdmin) {
        List<VisitRequestStatus> allowed = new ArrayList<>();
        switch (current) {
            case PENDING -> {
                if (isOwnerOrAdmin) {
                    allowed.add(ACCEPTED);
                    allowed.add(DECLINED);
                }
                if (isRequester) {
                    allowed.add(CANCELLED);
                }
            }
            case ACCEPTED -> {
                if (isOwnerOrAdmin) {
                    allowed.add(COMPLETED);
                }
                if (isOwnerOrAdmin || isRequester) {
                    allowed.add(CANCELLED);
                }
            }
            default -> {
                // DECLINED, CANCELLED, COMPLETED : états finaux
            }
        }
        return List.copyOf(allowed);
    }
}
