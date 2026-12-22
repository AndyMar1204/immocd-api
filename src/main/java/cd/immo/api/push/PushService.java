package cd.immo.api.push;

import cd.immo.api.entity.Notification;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashMap;
import java.util.Map;

/** Déclenche le push d'une notification enregistrée, une fois la transaction validée. */
@Service
@RequiredArgsConstructor
public class PushService {

    private final PushSender sender;
    private final PushGateway gateway;

    public void sendAfterCommit(Long userId, Notification n) {
        if (!gateway.enabled()) {
            return;
        }
        Map<String, String> data = new HashMap<>();
        data.put("notificationId", String.valueOf(n.getId()));
        data.put("type", n.getType().name());
        if (n.getLink() != null) {
            data.put("link", n.getLink());
        }
        Runnable push = () -> sender.send(userId, n.getTitle(), n.getBody(), data);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    push.run();
                }
            });
        } else {
            push.run();
        }
    }
}
