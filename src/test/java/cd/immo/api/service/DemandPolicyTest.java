package cd.immo.api.service;

import cd.immo.api.enums.DemandStatus;
import cd.immo.api.enums.ProposalStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DemandPolicyTest {

    @Test
    void onlyAdminValidatesAndOnlyRequesterCloses() {
        assertThat(DemandPolicy.allowedTransitions(DemandStatus.PENDING, false, true))
                .containsExactly(DemandStatus.ACTIVE, DemandStatus.REJECTED);
        assertThat(DemandPolicy.allowedTransitions(DemandStatus.PENDING, true, false)).containsExactly(DemandStatus.CLOSED);
        assertThat(DemandPolicy.allowedTransitions(DemandStatus.ACTIVE, false, false)).isEmpty();
        assertThat(DemandPolicy.allowedTransitions(DemandStatus.EXPIRED, true, true)).isEmpty();
    }

    @Test
    void requesterExtendsOpenOrExpiredDemandOnly() {
        assertThat(DemandPolicy.canExtend(DemandStatus.ACTIVE, true)).isTrue();
        assertThat(DemandPolicy.canExtend(DemandStatus.EXPIRED, true)).isTrue();
        assertThat(DemandPolicy.canExtend(DemandStatus.CLOSED, true)).isFalse();
        assertThat(DemandPolicy.canExtend(DemandStatus.REJECTED, true)).isFalse();
        assertThat(DemandPolicy.canExtend(DemandStatus.ACTIVE, false)).isFalse();
    }

    @Test
    void publisherWaitsForTheRequesterBeforeWritingAgain() {
        assertThat(DemandPolicy.canWrite(ProposalStatus.PROPOSED, false, false)).isFalse();
        assertThat(DemandPolicy.canWrite(ProposalStatus.PROPOSED, false, true)).isTrue();
        assertThat(DemandPolicy.canWrite(ProposalStatus.PROPOSED, true, false)).isTrue();
        assertThat(DemandPolicy.canWrite(ProposalStatus.ACCEPTED, false, false)).isTrue();
        assertThat(DemandPolicy.canWrite(ProposalStatus.DECLINED, true, true)).isFalse();
    }

    @Test
    void onlyRequesterAnswersAndMayStopAfterAccepting() {
        assertThat(DemandPolicy.allowedAnswers(ProposalStatus.PROPOSED, false)).isEmpty();
        assertThat(DemandPolicy.allowedAnswers(ProposalStatus.ACCEPTED, true)).containsExactly(ProposalStatus.DECLINED);
        assertThat(DemandPolicy.allowedAnswers(ProposalStatus.DECLINED, true)).isEmpty();
    }
}
