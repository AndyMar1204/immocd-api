
# ============================================================
# IMMO CD API - Dockerfile
# Spring Boot 3.5.7 | Java 17 | Maven
# Multi-stage build optimisé pour la production
# ============================================================

# ------------------------------------------------------------
# STAGE 1 : BUILD
# ------------------------------------------------------------
FROM maven:3.9.9-eclipse-temurin-17 AS builder

WORKDIR /app

# Copier les fichiers Maven en premier pour optimiser le cache
COPY pom.xml .

# Télécharger les dépendances
RUN mvn dependency:go-offline -B

# Copier les sources du projet
COPY src ./src

# Compiler et générer le JAR sans exécuter les tests
RUN mvn clean package -DskipTests -B

# ------------------------------------------------------------
# STAGE 2 : RUNTIME
# ------------------------------------------------------------
FROM eclipse-temurin:17-jre-jammy

LABEL maintainer="Andy Josué"
LABEL application="immo-cd-api"
LABEL description="API REST pour la plateforme immobilière Immo CD"

WORKDIR /app

# Installer les outils nécessaires et créer un utilisateur non-root
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system spring \
    && useradd --system --gid spring --home-dir /app spring

# Créer le dossier de stockage des fichiers uploadés
RUN mkdir -p /app/uploads \
    && chown -R spring:spring /app

# Récupérer le JAR compilé
COPY --from=builder /app/target/*.jar app.jar

# Permissions
RUN chown spring:spring /app/app.jar

# Utiliser un utilisateur non privilégié
USER spring:spring

# Port par défaut Spring Boot
EXPOSE 5000

# Paramètres JVM adaptés aux conteneurs
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+UseContainerSupport"

# Lancement de l'application
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -Dserver.port=${PORT:-5000} -jar app.jar"]
