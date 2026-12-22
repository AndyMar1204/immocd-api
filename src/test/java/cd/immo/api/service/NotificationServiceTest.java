package cd.immo.api.service;

import cd.immo.api.entity.Notification;
import cd.immo.api.entity.Property;
import cd.immo.api.entity.User;
import cd.immo.api.entity.VisitRequest;
import cd.immo.api.enums.NotificationType;
import cd.immo.api.enums.Role;
import cd.immo.api.enums.VisitRequestStatus;
import cd.immo.api.push.PushService;
import cd.immo.api.repository.NotificationRepository;
import cd.immo.api.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private NotificationRepository repository;
    @Mock private UserRepository userRepository;
    @Mock private PushService pushService;

    @InjectMocks private NotificationService service;

    private final User owner = User.builder().id(1L).firstName("Paul").lastName("Kabila").role(Role.PROPERTY_OWNER).build();
    private final User tenant = User.builder().id(2L).firstName("Marie").lastName("Tshala").role(Role.TENANT).build();
    private VisitRequest visit;

    @BeforeEach
    void setUp() {
        Property property = Property.builder().id(10L).title("Villa Gombe").owner(owner).build();
        visit = VisitRequest.builder().id(5L).property(property).requester(tenant)
                .preferredAt(LocalDateTime.of(2027, 1, 15, 10, 0)).build();
        lenient().when(userRepository.getReferenceById(any())).thenAnswer(inv ->
                User.builder().id(inv.getArgument(0)).build());
        lenient().when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void newVisitRequestNotifiesOwnerAndPushes() {
        service.visitRequested(visit);

        Notification n = captureSaved();
        assertThat(n.getRecipient().getId()).isEqualTo(1L);
        assertThat(n.getType()).isEqualTo(NotificationType.VISIT_REQUESTED);
        assertThat(n.getLink()).isEqualTo("/proprietaire/visites");
        assertThat(n.getBody()).contains("Marie Tshala", "Villa Gombe");
        verify(pushService).sendAfterCommit(eq(1L), any());
    }

    @Test
    void acceptedVisitNotifiesRequester() {
        visit.setStatus(VisitRequestStatus.ACCEPTED);
        visit.setConfirmedAt(LocalDateTime.of(2027, 1, 16, 14, 30));

        service.visitStatusChanged(visit, owner);

        Notification n = captureSaved();
        assertThat(n.getRecipient().getId()).isEqualTo(2L);
        assertThat(n.getType()).isEqualTo(NotificationType.VISIT_ACCEPTED);
        assertThat(n.getBody()).contains("16 janvier 2027");
    }

    @Test
    void cancellationNotifiesTheOtherParty() {
        visit.setStatus(VisitRequestStatus.CANCELLED);

        service.visitStatusChanged(visit, tenant);
        assertThat(captureSaved().getRecipient().getId()).isEqualTo(1L);

        reset(repository);
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service.visitStatusChanged(visit, owner);
        assertThat(captureSaved().getRecipient().getId()).isEqualTo(2L);
    }

    @Test
    void pendingPropertyNotifiesEveryActiveAdmin() {
        User admin1 = User.builder().id(7L).role(Role.ADMIN).build();
        User admin2 = User.builder().id(8L).role(Role.ADMIN).build();
        when(userRepository.findByRoleAndEnabledTrue(Role.ADMIN)).thenReturn(List.of(admin1, admin2));

        service.propertyPendingReview(visit.getProperty());

        verify(repository, times(2)).save(any());
    }

    @Test
    void adminActingOnOwnListingIsNotNotified() {
        service.propertyPublished(visit.getProperty(), owner);
        verifyNoInteractions(repository, pushService);
    }

    private Notification captureSaved() {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }
}
