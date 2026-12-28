FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/payment-service-*.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-Xms128m", "-Xmx256m", "-jar", "app.jar"]
