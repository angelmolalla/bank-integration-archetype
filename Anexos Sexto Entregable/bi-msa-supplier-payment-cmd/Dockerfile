FROM eclipse-temurin:21-jre
WORKDIR /app
ARG JAR_FILE=build/libs/bi-msa-supplier-payment-cmd-0.1.0.jar
COPY --chown=10001:10001 ${JAR_FILE} /app/app.jar
USER 10001:10001
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
