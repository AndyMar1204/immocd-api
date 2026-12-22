package cd.immo.api.enums;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/** Délai de recherche. Il court à partir de la validation : l'attente de modération n'est pas décomptée. */
@Schema(description = "Délai : URGENT (7 jours), ONE_MONTH (1 mois), THREE_MONTHS (3 mois)")
public enum DemandDeadline {
    URGENT(2),
    ONE_MONTH(5),
    THREE_MONTHS(5);

    private final int reminderDays;

    DemandDeadline(int reminderDays) {
        this.reminderDays = reminderDays;
    }

    public LocalDateTime expiresFrom(LocalDateTime start) {
        return switch (this) {
            case URGENT -> start.plusDays(7);
            case ONE_MONTH -> start.plusMonths(1);
            case THREE_MONTHS -> start.plusMonths(3);
        };
    }

    /** Date du rappel « votre demande se termine bientôt ». */
    public LocalDateTime reminderFor(LocalDateTime expiresAt) {
        return expiresAt.minusDays(reminderDays);
    }
}
