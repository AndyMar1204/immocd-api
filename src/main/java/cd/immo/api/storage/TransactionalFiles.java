package cd.immo.api.storage;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Aligne les fichiers sur la transaction en cours :
 * <ul>
 *     <li>un fichier à supprimer ne l'est qu'après le commit (si la transaction échoue, il reste en place) ;</li>
 *     <li>un fichier écrit pendant une transaction annulée est supprimé (pas de fichier orphelin).</li>
 * </ul>
 */
public final class TransactionalFiles {

    private TransactionalFiles() {
    }

    public static void deleteAfterCommit(StorageService storage, Collection<String> keys) {
        List<String> toDelete = keys.stream().filter(Objects::nonNull).distinct().toList();
        if (toDelete.isEmpty()) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            toDelete.forEach(storage::deleteQuietly);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                toDelete.forEach(storage::deleteQuietly);
            }
        });
    }

    public static void deleteOnRollback(StorageService storage, Collection<String> keys) {
        List<String> written = keys.stream().filter(Objects::nonNull).distinct().toList();
        if (written.isEmpty() || !TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    written.forEach(storage::deleteQuietly);
                }
            }
        });
    }
}
