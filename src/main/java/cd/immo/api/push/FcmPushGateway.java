package cd.immo.api.push;

import com.google.firebase.messaging.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Envoi via Firebase Cloud Messaging. */
@RequiredArgsConstructor
@Slf4j
class FcmPushGateway implements PushGateway {

    /** Canal Android créé par l'application (son et bannière). */
    static final String ANDROID_CHANNEL = "immo_cd_default";

    /** Limite de Firebase pour un envoi groupé. */
    private static final int BATCH = 500;

    private final FirebaseMessaging messaging;

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public List<String> send(List<String> tokens, String title, String body, Map<String, String> data) {
        List<String> invalid = new ArrayList<>();
        for (int from = 0; from < tokens.size(); from += BATCH) {
            List<String> batch = tokens.subList(from, Math.min(tokens.size(), from + BATCH));
            MulticastMessage message = MulticastMessage.builder()
                    .addAllTokens(batch)
                    .setNotification(Notification.builder().setTitle(title).setBody(body).build())
                    .putAllData(data)
                    .setAndroidConfig(AndroidConfig.builder()
                            .setPriority(AndroidConfig.Priority.HIGH)
                            .setNotification(AndroidNotification.builder()
                                    .setChannelId(ANDROID_CHANNEL)
                                    .setDefaultSound(true)
                                    .build())
                            .build())
                    .setApnsConfig(ApnsConfig.builder()
                            .setAps(Aps.builder().setSound("default").build())
                            .build())
                    .build();
            try {
                BatchResponse response = messaging.sendEachForMulticast(message);
                List<SendResponse> responses = response.getResponses();
                for (int i = 0; i < responses.size(); i++) {
                    FirebaseMessagingException error = responses.get(i).getException();
                    if (error == null) {
                        continue;
                    }
                    MessagingErrorCode code = error.getMessagingErrorCode();
                    if (code == MessagingErrorCode.UNREGISTERED || code == MessagingErrorCode.INVALID_ARGUMENT
                            || code == MessagingErrorCode.SENDER_ID_MISMATCH) {
                        invalid.add(batch.get(i));
                    } else {
                        log.warn("Push non envoyé ({}) : {}", code, error.getMessage());
                    }
                }
            } catch (FirebaseMessagingException e) {
                log.warn("Échec de l'envoi push : {}", e.getMessage());
            }
        }
        return invalid;
    }
}
