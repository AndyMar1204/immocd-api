package cd.immo.api.push;

import java.util.List;
import java.util.Map;

/** Envoi effectif des messages push ; {@link #DISABLED} quand Firebase n'est pas configuré. */
public interface PushGateway {

    PushGateway DISABLED = new PushGateway() {
        @Override
        public boolean enabled() {
            return false;
        }

        @Override
        public List<String> send(List<String> tokens, String title, String body, Map<String, String> data) {
            return List.of();
        }
    };

    boolean enabled();

    /**
     * Envoie le message à ces appareils.
     *
     * @return les jetons refusés définitivement par Firebase (application désinstallée…), à supprimer
     */
    List<String> send(List<String> tokens, String title, String body, Map<String, String> data);
}
