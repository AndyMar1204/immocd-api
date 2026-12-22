package cd.immo.api.service;

import cd.immo.api.dto.DemandResponse;
import cd.immo.api.dto.DemandStatusRequest;
import cd.immo.api.entity.PropertyDemand;
import cd.immo.api.entity.User;
import cd.immo.api.enums.*;
import cd.immo.api.exception.ConflictException;
import cd.immo.api.exception.ResourceNotFoundException;
import cd.immo.api.mapper.EntityMapper;
import cd.immo.api.repository.PropertyDemandRepository;
import cd.immo.api.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DemandServiceTest {

    @Mock private PropertyDemandRepository demandRepository;
    @Mock private UserRepository userRepository;
    @Mock private EntityMapper mapper;
    @Mock private NotificationService notificationService;

    @InjectMocks private DemandService service;

    private final User marie = User.builder().id(1L).firstName("Marie").lastName("Tshala").phone("+243811111111")
            .role(Role.TENANT).build();
    private final User owner = User.builder().id(2L).firstName("Paul").role(Role.PROPERTY_OWNER).build();
    private final User admin = User.builder().id(3L).role(Role.ADMIN).build();
    private PropertyDemand demand;

    @BeforeEach
    void setUp() {
        demand = PropertyDemand.builder().id(9L).requester(marie).transactionType(TransactionType.RENT)
                .propertyType(PropertyType.MAISON).city("Bukavu").maxBudget(BigDecimal.valueOf(400))
                .currency(CurrencyCode.USD).deadline(DemandDeadline.ONE_MONTH).build();
        lenient().when(demandRepository.findWithRequesterById(9L)).thenReturn(Optional.of(demand));
    }

    @Test
    void deadlineStartsWhenAdminValidates() {
        LocalDateTime before = LocalDateTime.now();

        service.changeStatus(9L, admin, new DemandStatusRequest(DemandStatus.ACTIVE, null));

        assertThat(demand.getStatus()).isEqualTo(DemandStatus.ACTIVE);
        assertThat(demand.getExpiresAt()).isAfterOrEqualTo(before.plusMonths(1));
        assertThat(demand.getRemindAt()).isEqualTo(demand.getExpiresAt().minusDays(5));
        verify(notificationService).demandPublished(demand);
    }

    @Test
    void publisherSeesOnlyTheFirstNameAndOnlyOnceValidated() {
        assertThatThrownBy(() -> service.get(9L, owner)).isInstanceOf(ResourceNotFoundException.class);

        demand.open(DemandDeadline.URGENT, LocalDateTime.now());
        DemandResponse seen = service.get(9L, owner);

        assertThat(seen.requester().fullName()).isEqualTo("Marie");
        assertThat(seen.requester().phone()).isNull();
        assertThat(seen.requester().id()).isNull();
        verifyNoInteractions(mapper);
    }

    @Test
    void overdueDemandIsExpiredEvenBeforeTheScheduledTask() {
        demand.open(DemandDeadline.URGENT, LocalDateTime.now().minusDays(8));

        assertThat(service.get(9L, marie).status()).isEqualTo(DemandStatus.EXPIRED);
        assertThatThrownBy(() -> service.get(9L, owner)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void extensionMustLastLongerThanTheCurrentDeadline() {
        demand.open(DemandDeadline.THREE_MONTHS, LocalDateTime.now());

        assertThatThrownBy(() -> service.extend(9L, marie, DemandDeadline.URGENT)).isInstanceOf(ConflictException.class);
    }

    @Test
    void scheduledTaskNotifiesOnlyWhatItClaimed() {
        when(demandRepository.findByStatusAndRemindAtLessThanEqualAndExpiresAtAfter(any(), any(), any()))
                .thenReturn(List.of(demand));
        when(demandRepository.findByStatusAndExpiresAtLessThanEqual(any(), any())).thenReturn(List.of(demand));
        when(demandRepository.claimReminder(eq(9L), any())).thenReturn(0);
        when(demandRepository.expire(eq(9L), any())).thenReturn(1);

        service.processDeadlines();

        verify(notificationService, never()).demandExpiring(any());
        verify(notificationService).demandExpired(demand);
    }
}
