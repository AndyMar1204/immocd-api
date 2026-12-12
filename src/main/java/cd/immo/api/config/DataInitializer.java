package cd.immo.api.config;

import cd.immo.api.entity.User;
import cd.immo.api.enums.Role;
import cd.immo.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Crée un administrateur initial si aucun n'existe et si app.admin.password est renseigné. */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties props;

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        AppProperties.Admin admin = props.admin();
        if (admin == null || admin.password() == null || admin.password().isBlank()) {
            log.warn("Aucun administrateur n'existe et ADMIN_PASSWORD est vide : aucun compte ADMIN créé.");
            return;
        }
        userRepository.save(User.builder()
                .firstName(admin.firstName())
                .lastName(admin.lastName())
                .email(admin.email().trim().toLowerCase())
                .password(passwordEncoder.encode(admin.password()))
                .role(Role.ADMIN)
                .build());
        log.info("Compte administrateur initial créé : {}", admin.email());
    }
}
