FROM tomcat:10.1.62-jdk25-temurin-noble
COPY advanced/target/market-pulse.war /usr/local/tomcat/webapps/ROOT.war
