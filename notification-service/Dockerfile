FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/notification-service-*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-Xms128m", "-Xmx256m", "-jar", "app.jar"]
