FROM gradle:8.9-jdk17 AS build
WORKDIR /app

COPY build.gradle.kts gradle.properties ./
COPY gradle ./gradle
COPY shared ./shared
COPY server ./server

RUN printf 'pluginManagement {\n  repositories { gradlePluginPortal(); mavenCentral() }\n}\ndependencyResolutionManagement {\n  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)\n  repositories { mavenCentral() }\n}\nrootProject.name = "CardGame108"\ninclude(":shared")\ninclude(":server")\n' > settings.gradle.kts

RUN gradle :server:fatJar --no-daemon

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/server/build/libs/card108-server-all.jar /app/server.jar

ENV PORT=8080
ENV HOST=0.0.0.0
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=10s \
  CMD wget -qO- http://localhost:8080/health || exit 1

ENTRYPOINT ["java", "-Xmx256m", "-jar", "/app/server.jar"]
