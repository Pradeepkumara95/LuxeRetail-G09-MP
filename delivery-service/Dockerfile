FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/delivery-service-*.jar app.jar
EXPOSE 8084
ENTRYPOINT ["java", "-Xms128m", "-Xmx256m", "-jar", "app.jar"]
