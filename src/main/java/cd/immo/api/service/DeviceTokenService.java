package cd.immo.api.service;

import cd.immo.api.dto.DeviceTokenRequest;
import cd.immo.api.entity.DeviceToken;
import cd.immo.api.entity.User;
import cd.immo.api.repository.DeviceTokenRepository;
import cd.immo.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** Appareils qui reçoivent les notifications push. */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class DeviceTokenService {

    /** Un jeton que l'application n'a pas renouvelé depuis ce délai est considéré comme abandonné. */
    static final int STALE_DAYS = 60;

    private final DeviceTokenRepository repository;
    private final UserRepository userRepository;

    /**
     * Enregistre (ou rattache) le jeton à l'utilisateur connecté. Un même téléphone utilisé par un autre compte
     * est rattaché au dernier compte connecté : l'ancien ne reçoit plus ses notifications.
     */
    public void register(User user, DeviceTokenRequest req) {
        String platform = req.platform() == null ? "android" : req.platform();
        DeviceToken device = repository.findByToken(req.token().trim())
                .orElseGet(() -> DeviceToken.builder().token(req.token().trim()).build());
        device.setUser(userRepository.getReferenceById(user.getId()));
        device.setPlatform(platform);
        device.setUpdatedAt(LocalDateTime.now());
        repository.save(device);
    }

    /** À la déconnexion : l'appareil ne reçoit plus les notifications de ce compte. */
    public void unregister(User user, String token) {
        repository.deleteByTokenAndUserId(token.trim(), user.getId());
    }

    /** Purge quotidienne (3 h 30) des jetons abandonnés. */
    @Scheduled(cron = "0 30 3 * * *")
    public void purgeStale() {
        int deleted = repository.deleteStale(LocalDateTime.now().minusDays(STALE_DAYS));
        if (deleted > 0) {
            log.info("{} jeton(s) push abandonné(s) supprimé(s).", deleted);
        }
    }
}
