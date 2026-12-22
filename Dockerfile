# ═══ FUNder in un'unica "scatola" (immagine Docker) ═══
# Dentro c'è il backend Spring Boot che serve anche il sito React già costruito.
# Costruire:  docker build -t funder .
# Le impostazioni (database, email, ...) si passano come variabili d'ambiente: vedi docs/ONLINE.md.

# ── 1. Costruisce il sito React (npm run build → cartella dist) ──
FROM node:22-alpine AS sito
WORKDIR /sito
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# ── 2. Costruisce il backend, con il sito dentro (src/main/resources/static) ──
FROM eclipse-temurin:21-jdk AS backend
WORKDIR /backend
COPY backend/mvnw backend/pom.xml ./
COPY backend/.mvn .mvn
RUN ./mvnw -B -q dependency:go-offline
COPY backend/src src
COPY --from=sito /sito/dist src/main/resources/static
RUN ./mvnw -B -q package -DskipTests && cp target/backend-*.jar app.jar

# ── 3. La scatola finale: solo Java (niente strumenti di costruzione) ──
FROM eclipse-temurin:21-jre
# Un utente senza privilegi: se qualcuno trovasse un buco, non sarebbe "root"
RUN groupadd --system funder && useradd --system --gid funder --home /app funder \
    && mkdir -p /data/media && chown -R funder:funder /data
WORKDIR /app
COPY --from=backend /backend/app.jar app.jar
USER funder
ENV SPRING_PROFILES_ACTIVE=prod \
    MEDIA_CARTELLA=/data/media \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
# Le foto caricate: va collegato un disco che sopravvive agli aggiornamenti
VOLUME /data/media
EXPOSE 8080
# Controllo di salute per l'hosting: http://<server>:8080/actuator/health risponde {"status":"UP"}
ENTRYPOINT ["java", "-jar", "app.jar"]
