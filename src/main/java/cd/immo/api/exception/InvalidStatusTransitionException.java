package cd.immo.api.exception;

import cd.immo.api.enums.PropertyStatus;
import org.springframework.http.HttpStatus;

public class InvalidStatusTransitionException extends ApiException {

    public InvalidStatusTransitionException(PropertyStatus from, PropertyStatus to) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_STATUS_TRANSITION",
                "Transition de statut interdite : " + from + " → " + to + ".");
    }

    public InvalidStatusTransitionException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_STATUS_TRANSITION", message);
    }
}
