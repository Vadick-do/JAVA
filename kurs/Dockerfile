FROM maven:3.10.0-eclipse-temurin-21-noble AS build
WORKDIR /app
COPY pom.xml ./
COPY .mvn/ .mvn/
COPY src/ src/
RUN mvn -B -ntp package

FROM build AS swagger-assets
WORKDIR /swagger
RUN jar xf /app/target/swagger/swagger-ui.jar && \
    mkdir assets && \
    cp META-INF/resources/webjars/swagger-ui/*/swagger-ui.css \
       META-INF/resources/webjars/swagger-ui/*/swagger-ui-bundle.js assets/

FROM nginx:1.30.8-alpine AS swagger
COPY swagger/default.conf /etc/nginx/conf.d/default.conf
COPY swagger/index.html /usr/share/nginx/html/index.html
COPY --from=swagger-assets /swagger/assets/ /usr/share/nginx/html/swagger/assets/

FROM eclipse-temurin:21.0.13_9-jre-noble AS java-runtime
WORKDIR /app

FROM java-runtime AS client
COPY --from=build /app/target/client/*.jar /app/booking-client.jar
COPY --from=build /app/target/client/dependency/ /app/dependency/
ENTRYPOINT ["java", "-jar", "/app/booking-client.jar"]

FROM java-runtime AS runtime
COPY --from=build /app/target/booking-backend-java-*.jar /app/booking.jar
COPY --from=build /app/target/dependency/ /app/dependency/
ENTRYPOINT ["java", "-jar", "/app/booking.jar"]
