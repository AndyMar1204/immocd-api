package cd.immo.api.service;

import cd.immo.api.controller.UserController;
import cd.immo.api.dto.DeleteAccountRequest;
import cd.immo.api.entity.Property;
import cd.immo.api.entity.PropertyPhoto;
import cd.immo.api.entity.User;
import cd.immo.api.exception.UnauthorizedException;
import cd.immo.api.mapper.EntityMapper;
import cd.immo.api.repository.DeviceTokenRepository;
import cd.immo.api.repository.FavoriteRepository;
import cd.immo.api.repository.NotificationRepository;
import cd.immo.api.repository.PropertyRepository;
import cd.immo.api.repository.RefreshTokenRepository;
import cd.immo.api.repository.SavedSearchRepository;
import cd.immo.api.repository.UserRepository;
import cd.immo.api.repository.VisitRequestRepository;
import cd.immo.api.security.GoogleIdentity;
import cd.immo.api.security.GoogleTokenVerifier;
import cd.immo.api.storage.ImageService;
import cd.immo.api.storage.StorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceAccountDeletionTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EntityMapper mapper;
    @Mock private ImageService imageService;
    @Mock private StorageService storage;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private PropertyRepository propertyRepository;
    @Mock private FavoriteRepository favoriteRepository;
    @Mock private VisitRequestRepository visitRequestRepository;
    @Mock private SavedSearchRepository savedSearchRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private NotificationRepository notificationRepository;
    @Mock private DeviceTokenRepository deviceTokenRepository;
    @Mock private GoogleTokenVerifier googleTokenVerifier;

    @InjectMocks private UserService userService;

    @Test
    void deletesRelatedRecordsAndSchedulesAllAccountFilesForDeletion() {
        User user = User.builder().id(17L).password("encoded").profilePhotoUrl("/files/profiles/avatar.jpg").build();
        PropertyPhoto photo = PropertyPhoto.builder()
                .storageKey("properties/17/photo-lg.jpg")
                .thumbnailKey("properties/17/photo-sm.jpg")
                .build();
        Property property = Property.builder().id(42L).photos(List.of(photo)).legacyPhotoUrls(List.of()).build();
        when(userRepository.findById(17L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("current", "encoded")).thenReturn(true);
        when(propertyRepository.findByOwnerId(17L)).thenReturn(List.of(property));
        when(storage.keyOf("/files/profiles/avatar.jpg")).thenReturn(Optional.of("profiles/avatar.jpg"));

        userService.deleteAccount(user, new DeleteAccountRequest("current", null));

        InOrder deletionOrder = inOrder(visitRequestRepository, favoriteRepository, savedSearchRepository,
                refreshTokenRepository, propertyRepository, userRepository);
        deletionOrder.verify(visitRequestRepository).deleteByRequesterId(17L);
        deletionOrder.verify(favoriteRepository).deleteByUserId(17L);
        deletionOrder.verify(visitRequestRepository).deleteByPropertyIdIn(List.of(42L));
        deletionOrder.verify(favoriteRepository).deleteByPropertyIdIn(List.of(42L));
        deletionOrder.verify(savedSearchRepository).deleteByUserId(17L);
        deletionOrder.verify(refreshTokenRepository).deleteByUserId(17L);
        verify(notificationRepository).deleteByRecipientId(17L);
        verify(deviceTokenRepository).deleteByUserId(17L);
        deletionOrder.verify(propertyRepository).deleteAll(List.of(property));
        deletionOrder.verify(userRepository).delete(user);

        verify(storage).deleteQuietly("profiles/avatar.jpg");
        verify(storage).deleteQuietly("properties/17/photo-lg.jpg");
        verify(storage).deleteQuietly("properties/17/photo-sm.jpg");
    }

    @Test
    void rejectsIncorrectPasswordWithoutDeletingAnything() {
        User user = User.builder().id(17L).password("encoded").build();
        when(userRepository.findById(17L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "encoded")).thenReturn(false);

        assertThatThrownBy(() -> userService.deleteAccount(user, new DeleteAccountRequest("wrong", null)))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Le mot de passe actuel est incorrect.");

        verifyNoInteractions(propertyRepository, favoriteRepository, visitRequestRepository,
                savedSearchRepository, refreshTokenRepository, storage);
        verify(userRepository, never()).delete(any(User.class));
    }

    @Test
    void googleAccountIsDeletedAfterGoogleConfirmation() {
        User user = googleUser();
        when(userRepository.findById(17L)).thenReturn(Optional.of(user));
        when(googleTokenVerifier.verify("jeton")).thenReturn(identity("google-17"));

        userService.deleteAccount(user, new DeleteAccountRequest(null, "jeton"));

        verify(userRepository).delete(user);
    }

    @Test
    void googleAccountIsKeptWithoutGoogleConfirmationOrWithAnotherGoogleAccount() {
        User user = googleUser();
        when(userRepository.findById(17L)).thenReturn(Optional.of(user));
        when(googleTokenVerifier.verify("autre")).thenReturn(identity("google-99"));

        assertThatThrownBy(() -> userService.deleteAccount(user, new DeleteAccountRequest("devine", null)))
                .hasFieldOrPropertyWithValue("code", "GOOGLE_CONFIRMATION_REQUIRED");
        assertThatThrownBy(() -> userService.deleteAccount(user, new DeleteAccountRequest(null, "autre")))
                .hasFieldOrPropertyWithValue("code", "GOOGLE_ACCOUNT_MISMATCH");

        verify(userRepository, never()).delete(any(User.class));
    }

    private static User googleUser() {
        return User.builder().id(17L).password("inutilisable").passwordSet(false).googleId("google-17").build();
    }

    private static GoogleIdentity identity(String subject) {
        return new GoogleIdentity(subject, "ruth@gmail.com", true, null, "Ruth", "Kasongo", null);
    }

    @Test
    void endpointReturnsNoContentAfterDeletionRequest() {
        User user = User.builder().id(17L).build();
        UserService service = mock(UserService.class);
        UserController controller = new UserController(service, mock(AuthService.class));

        var response = controller.deleteMe(user, new DeleteAccountRequest("current", null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(response.getBody()).isNull();
        verify(service).deleteAccount(user, new DeleteAccountRequest("current", null));
    }
}
