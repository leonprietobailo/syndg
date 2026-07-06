FROM maven:3.9.11-eclipse-temurin-21 AS build

WORKDIR /workspace

COPY pom.xml pom.xml
COPY validation-core/pom.xml validation-core/pom.xml
COPY dataset-model/pom.xml dataset-model/pom.xml
COPY dataset-service/pom.xml dataset-service/pom.xml
COPY healing-orchestrator/pom.xml healing-orchestrator/pom.xml
COPY dataset-demo/pom.xml dataset-demo/pom.xml

COPY validation-core/src validation-core/src
COPY dataset-model/src dataset-model/src
COPY dataset-demo/src dataset-demo/src
COPY dataset-demo/databases dataset-demo/databases

RUN mvn -pl dataset-demo -am package

FROM eclipse-temurin:21-jre

WORKDIR /app

ENV DEMO_DATABASES_DIR=/app/databases

COPY --from=build /workspace/dataset-demo/target/dataset-demo-*.jar /app/dataset-demo.jar
COPY --from=build /workspace/dataset-demo/databases /app/databases

EXPOSE 8082

ENTRYPOINT ["java", "-jar", "/app/dataset-demo.jar"]
