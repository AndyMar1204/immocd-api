package cd.immo.api.service;

import cd.immo.api.entity.User;
import cd.immo.api.enums.Role;
import cd.immo.api.repository.UserRepository;
import cd.immo.api.security.GoogleIdentity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GoogleAccountServiceTest {

    private static final String PHOTO = "https://lh3.googleusercontent.com/a/photo";

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private RefreshTokenService refreshTokenService;

    @InjectMocks private GoogleAccountService service;

    @Test
    void createsAPasswordlessAccountWithGoogleNameAndPhoto() {
        when(passwordEncoder.encode(any())).thenReturn("aleatoire");
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        User user = service.create(identity("ruth@gmail.com", true, null));

        assertThat(user.getGoogleId()).isEqualTo("google-1");
        assertThat(user.getFirstName()).isEqualTo("Ruth");
        assertThat(user.getLastName()).isEqualTo("Kasongo");
        assertThat(user.getProfilePhotoUrl()).isEqualTo(PHOTO);
        assertThat(user.isPasswordSet()).isFalse();
        assertThat(user.isProfileCompleted()).isFalse();
        assertThat(user.getRole()).isEqualTo(Role.TENANT);
    }

    @Test
    void findsAnAlreadyLinkedAccountEvenIfItsGoogleEmailChanged() {
        User known = User.builder().id(5L).email("ancien@gmail.com").googleId("google-1").build();
        when(userRepository.findByGoogleId("google-1")).thenReturn(Optional.of(known));

        assertThat(service.findOrLink(identity("nouveau@gmail.com", true, null))).containsSame(known);

        verify(refreshTokenService, never()).revokeAll(any());
    }

    @Test
    void linkingAPasswordAccountCancelsItsPasswordAndSessions() {
        User existing = passwordAccount("ruth@gmail.com");
        when(userRepository.findByEmailIgnoreCase("ruth@gmail.com")).thenReturn(Optional.of(existing));
        when(passwordEncoder.encode(any())).thenReturn("aleatoire");

        User linked = service.findOrLink(identity("ruth@gmail.com", true, null)).orElseThrow();

        assertThat(linked).isSameAs(existing);
        assertThat(linked.getGoogleId()).isEqualTo("google-1");
        assertThat(linked.getPassword()).isEqualTo("aleatoire");
        assertThat(linked.isPasswordSet()).isFalse();
        assertThat(linked.isProfileCompleted()).isTrue();
        assertThat(linked.getRole()).isEqualTo(Role.PROPERTY_OWNER);
        assertThat(linked.getProfilePhotoUrl()).isEqualTo("/files/profiles/existante.jpg");
        assertThat(linked.getTokenVersion()).isEqualTo(1);
        verify(refreshTokenService).revokeAll(existing);
    }

    @Test
    void refusesToLinkWhenGoogleDoesNotGuaranteeTheAddress() {
        User existing = passwordAccount("ruth@exemple.cd");
        when(userRepository.findByEmailIgnoreCase("ruth@exemple.cd")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.findOrLink(identity("ruth@exemple.cd", true, null)))
                .hasFieldOrPropertyWithValue("code", "GOOGLE_LINK_REFUSED");

        assertThat(existing.getGoogleId()).isNull();
        assertThat(existing.getPassword()).isEqualTo("mot-de-passe");
    }

    @Test
    void linksAGoogleWorkspaceAddress() {
        when(userRepository.findByEmailIgnoreCase("ruth@exemple.cd"))
                .thenReturn(Optional.of(passwordAccount("ruth@exemple.cd")));

        assertThat(service.findOrLink(identity("ruth@exemple.cd", true, "exemple.cd")))
                .hasValueSatisfying(user -> assertThat(user.getGoogleId()).isEqualTo("google-1"));
    }

    @Test
    void refusesAnUnverifiedEmail() {
        assertThatThrownBy(() -> service.findOrLink(identity("ruth@gmail.com", false, null)))
                .hasFieldOrPropertyWithValue("code", "GOOGLE_EMAIL_NOT_VERIFIED");
        verifyNoInteractions(userRepository);
    }

    private static User passwordAccount(String email) {
        return User.builder().id(5L).email(email).password("mot-de-passe").role(Role.PROPERTY_OWNER)
                .profilePhotoUrl("/files/profiles/existante.jpg").build();
    }

    private static GoogleIdentity identity(String email, boolean verified, String domain) {
        return new GoogleIdentity("google-1", email, verified, domain, "Ruth", "Kasongo", PHOTO);
    }
}
