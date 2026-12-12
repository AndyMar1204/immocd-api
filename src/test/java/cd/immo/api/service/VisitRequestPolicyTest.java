package cd.immo.api.service;

import org.junit.jupiter.api.Test;

import static cd.immo.api.enums.VisitRequestStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

class VisitRequestPolicyTest {

    @Test
    void ownerAcceptsOrDeclinesPendingRequest() {
        assertThat(VisitRequestPolicy.allowedTransitions(PENDING, false, true)).containsExactly(ACCEPTED, DECLINED);
    }

    @Test
    void requesterCanOnlyCancel() {
        assertThat(VisitRequestPolicy.allowedTransitions(PENDING, true, false)).containsExactly(CANCELLED);
        assertThat(VisitRequestPolicy.allowedTransitions(ACCEPTED, true, false)).containsExactly(CANCELLED);
    }

    @Test
    void ownerCompletesOrCancelsAcceptedVisit() {
        assertThat(VisitRequestPolicy.allowedTransitions(ACCEPTED, false, true)).containsExactly(COMPLETED, CANCELLED);
    }

    @Test
    void finalStatesAllowNothing() {
        for (var status : new cd.immo.api.enums.VisitRequestStatus[]{DECLINED, CANCELLED, COMPLETED}) {
            assertThat(VisitRequestPolicy.allowedTransitions(status, true, true)).isEmpty();
        }
    }

    @Test
    void strangerGetsNothing() {
        assertThat(VisitRequestPolicy.allowedTransitions(PENDING, false, false)).isEmpty();
    }
}
