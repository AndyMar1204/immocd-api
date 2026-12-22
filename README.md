# Immo CD — API REST immobilière (Spring Boot)

API de gestion d'annonces immobilières (**achat, vente, location**) avec rôles, JWT, modération et documentation Swagger en français.

**Stack** : Java 17 · Spring Boot 3.5 · Spring Security (JWT / jjwt 0.12) · Spring Data JPA · MySQL 8 · Lombok · springdoc-openapi 2.6

## Démarrage rapide

```bash
docker compose up -d                                   # MySQL (base immo_cd, utilisateur immo/immo)
mvn spring-boot:run -Dspring-boot.run.profiles=dev     # profil dev : secret JWT + admin de test
```

- Swagger UI : http://localhost:8080/swagger-ui.html
- OpenAPI JSON : http://localhost:8080/v3/api-docs
- Admin de test (profil `dev`) : `admin@immo.cd` / `Admin@12345`

Tests : `mvn test`

## Variables d'environnement (production)

| Variable | Rôle | Défaut |
|---|---|---|
| `JWT_SECRET` | **Obligatoire**, clé Base64 de 32 octets minimum (`openssl rand -base64 64`). L'API refuse de démarrer sans. | — |
| `DB_HOST` `DB_PORT` `DB_NAME` `DB_USERNAME` `DB_PASSWORD` | Connexion MySQL | localhost / 3306 / immo_cd / immo / immo |
| `JWT_EXPIRATION_MS` | Durée de vie du jeton d'accès | 900000 (15 min) |
| `JWT_REFRESH_EXPIRATION_MS` | Durée de vie du refresh token | 2592000000 (30 jours) |
| `RATE_LIMIT_MAX_ATTEMPTS` `RATE_LIMIT_WINDOW_SECONDS` | Échecs de connexion tolérés par e-mail et par fenêtre (la limite par IP sur `/api/auth/**` vaut 5 fois cette valeur) | 10 / 60 |
| `CORS_ALLOWED_ORIGINS` | Origines autorisées, séparées par des virgules (ajouter `http://localhost:8100` pour `ionic serve`) | http://localhost:3000, capacitor://localhost, http://localhost |
| `ADMIN_EMAIL` `ADMIN_PASSWORD` | Admin créé au 1er démarrage (ignoré si `ADMIN_PASSWORD` vide ; aucune valeur par défaut) | admin@immo.cd / — |
| `GOOGLE_CLIENT_IDS` | ID client OAuth « Application Web » de Google, le même que `googleClientId` dans l'application. Vide = connexion avec Google désactivée | — |
| `UPLOAD_DIR` | Dossier des fichiers téléversés (photos d'annonces et de profil) | uploads |
| `DDL_AUTO` | `update` (dev) ou `validate` (prod avec Flyway) | update |

## Architecture

```
cd.immo.api
├── config/         AppProperties, SecurityConfig, CorsConfig, OpenApiConfig, AppConfig (beans), WebConfig, JpaConfig, DataInitializer
├── security/       JwtService, JwtAuthenticationFilter, CustomUserDetailsService, EntryPoint (401), AccessDeniedHandler (403)
├── controller/     AuthController, UserController, PropertyController
├── service/        AuthService, UserService, PropertyService, FileStorageService
├── repository/     UserRepository, PropertyRepository (Specifications + EntityGraph)
├── specification/  PropertySpecifications (filtres dynamiques)
├── entity/ enums/  User, Property, Address (embeddable) · Role, PropertyStatus, PropertyType, TransactionType, CurrencyCode
├── dto/ mapper/    Records de requête / réponse + EntityMapper
└── exception/      ApiException + exceptions métier + GlobalExceptionHandler
```

## Endpoints

| Méthode | Route | Accès |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login`, `/api/auth/refresh`, `/api/auth/logout` | Public (limité : 429 + `Retry-After`) |
| GET | `/account/delete` | Public — formulaire de connexion et demande de suppression de compte |
| GET | `/api/properties`, `/api/properties/{id}` | Public (seules les annonces publiées sont listées) |
| GET | `/api/properties/me` | Connecté |
| POST / PUT / PATCH `/{id}/status` / DELETE | `/api/properties[/{id}]` | ADMIN, AGENCY_OWNER, AGENT, PROPERTY_OWNER (propriétaire de l'annonce ou ADMIN) |
| GET | `/api/properties/moderation` | ADMIN |
| POST | `/api/properties/{id}/photos` (multipart, champ `files` répétable) | Propriétaire de l'annonce ou ADMIN |
| DELETE | `/api/properties/{id}/photos/{photoId}` | Propriétaire de l'annonce ou ADMIN |
| PUT | `/api/properties/{id}/photos/order` (`{"photoIds":[…]}`, la première = couverture) | Propriétaire de l'annonce ou ADMIN |
| GET / PUT / DELETE | `/api/users/me` (DELETE : corps `{"currentPassword":"…"}`, réponse 204) · PUT `/api/users/me/password` (retourne de nouveaux jetons) | Connecté (JWT) |
| GET · GET `/ids` · PUT / DELETE `/{propertyId}` | `/api/me/favorites` | TENANT, BUYER |
| GET / POST · DELETE `/{id}` · GET `/{id}/results` | `/api/me/saved-searches` | TENANT, BUYER |
| POST | `/api/properties/{id}/visit-requests` | TENANT (location), BUYER (vente) |
| GET | `/api/me/visit-requests` | TENANT, BUYER |
| GET | `/api/me/received-visit-requests` | ADMIN, AGENCY_OWNER, AGENT, PROPERTY_OWNER |
| GET · PATCH `/{id}/status` | `/api/visit-requests/{id}` | Demandeur, propriétaire de l'annonce ou ADMIN |
| POST | `/api/demands` · GET `/api/me/demands` · POST `/api/demands/{id}/extend` | TENANT, BUYER |
| GET | `/api/demands` · POST `/api/demands/{id}/proposals` | ADMIN, AGENCY_OWNER, AGENT, PROPERTY_OWNER |
| GET | `/api/demands/moderation` | ADMIN |
| GET · PATCH `/{id}/status` | `/api/demands/{id}` | Demandeur, ADMIN (annonceurs : lecture d'une demande ouverte) |
| GET | `/api/me/proposals` · `/api/proposals/{id}` · GET / POST `/api/proposals/{id}/messages` | Demandeur et annonceur concernés |
| PATCH | `/api/proposals/{id}/status` | Demandeur |
| POST / DELETE | `/api/users/me/photo` | Connecté (JPEG/PNG/WebP, 2 Mo max) |
| GET / POST | `/api/users` · GET `/api/users/{id}` · PATCH `/{id}/role` · PATCH `/{id}/enabled` | ADMIN |

## Règles métier

- **Inscription publique** : tous les rôles sauf `ADMIN` (créé par un admin ou via `DataInitializer`), dont `TENANT` (locataire).
- **Sessions** : jeton d'accès de 15 min + refresh token de 30 jours (stocké haché, renouvelé à chaque usage). Réutiliser un refresh token déjà échangé révoque toutes les sessions du compte. Changer de mot de passe ou désactiver un compte invalide immédiatement tous les jetons.
- **Suppression de compte** : `DELETE /api/users/me` exige le JWT et le mot de passe actuel ; répond `204` en cas de succès et `401 INVALID_PASSWORD` si le mot de passe est incorrect. Les demandes de visite impliquant l'utilisateur, ses annonces, photos, favoris, recherches enregistrées, refresh tokens, profil et compte sont supprimés. Les fichiers locaux ou objet (S3/R2) sont effacés après validation de la transaction. La page publique `/account/delete` fournit un parcours Web de connexion et de suppression.
- **Locataire (`TENANT`)** : favoris, recherches enregistrées (10 max, compteur de nouvelles annonces), demandes de visite sur les biens **en location** uniquement (l'acheteur `BUYER`, sur les biens en vente).
- **Demandes de visite** : une seule demande en cours par bien et par personne. Propriétaire / ADMIN : `PENDING → ACCEPTED | DECLINED`, `ACCEPTED → COMPLETED | CANCELLED` ; demandeur : `PENDING | ACCEPTED → CANCELLED`. Le téléphone du propriétaire n'est communiqué qu'après acceptation. Quand un bien passe `SOLD` ou `RENTED`, ses demandes en cours sont annulées.
- **Demandes de biens** : `PENDING → ACTIVE | REJECTED` (ADMIN), `PENDING | ACTIVE → CLOSED` (demandeur), `ACTIVE → EXPIRED` à la fin du délai (7 jours, 1 mois ou 3 mois après la validation). Rappel 2 jours (urgent) ou 5 jours avant la fin ; prolongation possible, même après la fin. 5 demandes en cours maximum par personne. Les annonceurs ayant une annonce dans la ville sont notifiés ; tous peuvent voir la demande.
- **Propositions et discussions** : 3 annonces maximum par annonceur et par demande. Après son premier message, l'annonceur attend une réponse. Les numéros ne sont partagés qu'après `ACCEPTED` ; `DECLINED` les masque et ferme la discussion. Un ADMIN ne lit pas les discussions.
- **Création d'annonce** : statut `PENDING` (publiée directement si l'auteur est ADMIN).
- **Transitions de statut** :
  `PENDING → PUBLISHED | REJECTED` (ADMIN, motif obligatoire pour un rejet) ·
  `PUBLISHED → RESERVED | SOLD | RENTED` (propriétaire ou ADMIN) · `PUBLISHED → REJECTED` (ADMIN) ·
  `RESERVED → PUBLISHED | SOLD | RENTED` · `REJECTED → PENDING` (resoumission).
  `SOLD` uniquement pour une vente, `RENTED` uniquement pour une location.
- **Visibilité** : `PENDING` et `REJECTED` invisibles (404) sauf pour le propriétaire et les admins.
- **Erreurs** : format unique `ApiError` (`timestamp`, `status`, `error`, `code`, `message`, `path`, `fieldErrors`), y compris pour 401 / 403.

## Photos

- JPEG, PNG ou WebP, 8 Mo maximum par fichier, 10 photos par annonce (au-delà : 409 `PHOTO_LIMIT_REACHED`, rien n'est remplacé).
- Chaque photo est redimensionnée (1600 px), convertie en JPEG sans métadonnées (dont la position GPS) et dotée d'une vignette de 400 px. Les listes utilisent `coverThumbnailUrl` / `photoDetails[].thumbnailUrl`.
- Les fichiers ne sont supprimés qu'après validation de la transaction, et ceux écrits pendant une opération annulée sont effacés.
- `/files/**` est servi avec `Cache-Control: max-age=31536000, public, immutable` (noms de fichiers uniques).
- Au premier démarrage, `PropertyPhotoMigration` déplace les photos de l'ancienne colonne `property_photo_urls` vers la table `property_photos`.
- Le stockage passe par l'interface `StorageService` : une implémentation S3 / MinIO / R2 peut remplacer `LocalStorageService` sans toucher aux services.

## Pistes d'évolution

Rattachement agent ↔ agence (droits de l'AGENCY_OWNER sur les annonces de ses agents), baux et loyers pour les locataires, notifications des alertes, migrations Flyway (la classe `LegacySchemaUpgrader` est provisoire), stockage S3.
