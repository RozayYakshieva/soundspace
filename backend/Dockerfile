FROM public.ecr.aws/docker/library/maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml ./
COPY src ./src
RUN mvn -B -ntp package

FROM public.ecr.aws/docker/library/eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/soundspace.jar ./soundspace.jar
RUN mkdir -p /app/media && chown 10001:10001 /app/media
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/soundspace.jar"]
