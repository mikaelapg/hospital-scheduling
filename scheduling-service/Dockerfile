# Imagem do scheduling-service. O contexto do build é a raiz do repositório:
#   docker build -f scheduling-service/Dockerfile -t scheduling-service .

# --- Etapa 1: compila o jar com o Maven wrapper do projeto ---
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Primeiro só os poms, para que as dependências fiquem numa camada de cache própria:
# mudar o código não baixa tudo de novo.
COPY mvnw pom.xml ./
COPY .mvn .mvn
COPY scheduling-service/pom.xml scheduling-service/
COPY notification-service/pom.xml notification-service/
RUN ./mvnw -B -ntp -q -pl scheduling-service -am dependency:go-offline

COPY scheduling-service/src scheduling-service/src
RUN ./mvnw -B -ntp -q -pl scheduling-service -am package -DskipTests

# --- Etapa 2: só o JRE e o jar, rodando com um usuário sem privilégios ---
FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system app \
    && useradd --system --gid app --no-create-home app
WORKDIR /app
COPY --from=build /workspace/scheduling-service/target/scheduling-service-1.0.0.jar app.jar
USER app
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --start-period=60s --retries=10 \
    CMD curl -fsS http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
