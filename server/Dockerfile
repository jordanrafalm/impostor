FROM eclipse-temurin:21-jre
WORKDIR /service
COPY build/service/*.jar ./
USER 10001:10001
ENTRYPOINT ["java","-cp","/service/*","com.impostor.server.MainKt"]
