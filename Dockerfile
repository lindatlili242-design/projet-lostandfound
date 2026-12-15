FROM maven:3.9.11-eclipse-temurin-21 AS maven
FROM eclipse-temurin:25-jdk AS build
COPY --from=maven /usr/share/maven /opt/maven
WORKDIR /build
COPY pom.xml .
COPY src src
RUN /opt/maven/bin/mvn -B -ntp package dependency:copy-dependencies \
    -DincludeArtifactIds=gson,sqlite-jdbc,postgresql,checker-qual -DoutputDirectory=/build/target/serveur-lib

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/target/classes /app/classes
COPY supabase/prod-ca-2021.crt /app/prod-ca-2021.crt
COPY --from=build /build/target/serveur-lib /app/lib
ENV PORT=10000 ECOCITY_SERVER_DIR=/app/data-serveur
EXPOSE 10000
CMD ["java", "--enable-native-access=ALL-UNNAMED", "-Djava.net.preferIPv4Stack=true", "-cp", "/app/classes:/app/lib/*", "service.ServeurEcocity"]
