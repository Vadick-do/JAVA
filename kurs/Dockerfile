FROM maven:3.10.0-eclipse-temurin-21-noble AS build
WORKDIR /app
COPY pom.xml ./
COPY .mvn/ .mvn/
COPY src/ src/
RUN mvn -B -ntp verify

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
