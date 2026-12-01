FROM maven:3.9.16-eclipse-temurin-25 AS build
WORKDIR /workspace

COPY pom.xml ./
COPY advanced/pom.xml advanced/
COPY advanced/src/main/ advanced/src/main/
RUN --mount=type=cache,target=/root/.m2 mvn --batch-mode --no-transfer-progress package

FROM tomcat:10.1.62-jdk25-temurin-noble
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
COPY --from=build /workspace/advanced/target/market-pulse.war /usr/local/tomcat/webapps/ROOT.war
