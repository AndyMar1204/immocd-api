package cd.immo.api.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Mise à niveau ponctuelle d'un schéma existant, en attendant les migrations Flyway (lot 3 du plan).
 * <p>
 * Hibernate 6 crée les colonnes d'énumération en type ENUM MySQL ; ajouter une valeur (rôle TENANT) y
 * provoquerait une erreur « Data truncated ». Ce composant convertit la colonne users.role en VARCHAR(30)
 * si nécessaire. Il renseigne aussi updated_at pour les photos antérieures à cette colonne.
 * Idempotent : ne fait rien si la base est déjà à jour ou si ce n'est pas MySQL.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
@Slf4j
public class LegacySchemaUpgrader implements ApplicationRunner {

    private final JdbcTemplate jdbc;

    @Override
    public void run(ApplicationArguments args) {
        try {
            List<String> types = jdbc.queryForList("""
                    select data_type from information_schema.columns
                    where table_schema = database() and table_name = 'users' and column_name = 'role'""", String.class);
            if (!types.isEmpty() && "enum".equalsIgnoreCase(types.get(0))) {
                jdbc.execute("alter table users modify column role varchar(30) not null");
                log.info("Colonne users.role convertie de ENUM en VARCHAR(30) (ajout du rôle TENANT).");
            }
        } catch (RuntimeException e) {
            log.warn("Vérification du schéma ignorée : {}", e.getMessage());
        }
        try {
            int filled = jdbc.update("update property_photos set updated_at = created_at where updated_at is null");
            if (filled > 0) {
                log.info("property_photos.updated_at initialisé pour {} photo(s) existante(s).", filled);
            }
        } catch (RuntimeException e) {
            log.warn("Initialisation de property_photos.updated_at ignorée : {}", e.getMessage());
        }
    }
}
