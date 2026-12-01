FROM maven:3.9.9-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline

COPY src ./src
RUN mvn -B -ntp -DskipTests package dependency:copy-dependencies

FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

COPY --from=build /app/target/classes ./classes
COPY --from=build /app/target/dependency ./dependency

ENTRYPOINT ["java", "-cp", "classes:dependency/*", "com.montech.GerarPDF"]
