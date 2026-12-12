package cd.immo.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Active le remplissage automatique de created_at / updated_at et les tâches planifiées (purge des jetons). */
@Configuration
@EnableJpaAuditing
@EnableScheduling
public class JpaConfig {
}
