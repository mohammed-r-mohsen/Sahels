FROM mirror.gcr.io/library/maven:3.9-eclipse-temurin-21 AS build
ARG MODULE
WORKDIR /src
ENV MAVEN_OPTS="-Xmx384m -XX:+UseSerialGC"
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -q -s /src/maven-settings.xml -DskipTests -T 1 \
    -Dmaven.wagon.http.retryHandler.count=5 \
    -Dhttp.keepAlive=false \
    -Dmaven.wagon.http.pool=false \
    package -pl ${MODULE} -am

FROM mirror.gcr.io/library/eclipse-temurin:21-jre-alpine
ARG MODULE
ENV JAVA_OPTS=""
COPY --from=build /src/${MODULE}/target/*.jar /app.jar
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app.jar"]
