package cd.immo.api.push;

import cd.immo.api.repository.DeviceTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/** Envoi asynchrone : l'appel à Firebase ne ralentit jamais la requête de l'utilisateur. */
@Component
@RequiredArgsConstructor
@Slf4j
public class PushSender {

    private final DeviceTokenRepository tokens;
    private final PushGateway gateway;

    @Async
    @Transactional
    public void send(Long userId, String title, String body, Map<String, String> data) {
        try {
            List<String> userTokens = tokens.findTokensByUserId(userId);
            if (userTokens.isEmpty()) {
                return;
            }
            List<String> invalid = gateway.send(userTokens, title, body, data);
            if (!invalid.isEmpty()) {
                tokens.deleteByTokenIn(invalid);
                log.info("{} jeton(s) push expiré(s) supprimé(s) pour l'utilisateur {}.", invalid.size(), userId);
            }
        } catch (RuntimeException e) {
            log.warn("Notification push non envoyée à l'utilisateur {} : {}", userId, e.getMessage());
        }
    }
}
