package cd.immo.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Documentation Swagger / OpenAPI en français. */
@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI immoCdOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("API Immo CD – Plateforme immobilière")
                        .version("1.0.0")
                        .description("""
                                API REST de gestion d'annonces immobilières : **achat, vente et location**.

                                **Authentification** : connectez-vous via `POST /api/auth/login`, copiez le jeton \
                                `accessToken`, puis cliquez sur **Authorize** et collez-le (sans le préfixe « Bearer »). \
                                Le jeton d'accès expire après 15 minutes : échangez le `refreshToken` sur \
                                `POST /api/auth/refresh`.

                                **Rôles** : `ADMIN`, `AGENCY_OWNER`, `AGENT`, `PROPERTY_OWNER`, `BUYER`, `TENANT` (locataire).

                                **Cycle de vie d'une annonce** : `PENDING` → (modération) `PUBLISHED` ou `REJECTED` \
                                → `RESERVED` / `SOLD` / `RENTED`.
                                """)
                        .contact(new Contact().name("Équipe Immo CD").email("contact@immo.cd"))
                        .license(new License().name("Propriétaire")))
                .components(new Components().addSecuritySchemes(BEARER_AUTH,
                        new SecurityScheme()
                                .name(BEARER_AUTH)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Jeton JWT obtenu via /api/auth/login ou /api/auth/register")));
    }
}
