# 운영 배포용 백엔드 이미지 (docker-compose.prod.yml에서 빌드)
# 1단계: Gradle로 실행 가능한 jar를 만든다. 테스트는 CI에서 돌리므로 여기서는 생략한다.
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app

# 의존성만 먼저 받아 두면 소스만 바뀐 경우 이 단계를 캐시로 건너뛴다.
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null

COPY src src
RUN ./gradlew --no-daemon bootJar \
    && cp "$(ls build/libs/*.jar | grep -v plain | head -n 1)" app.jar

# 2단계: 실행에 필요한 JRE와 jar만 담는다.
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 1001 --no-create-home app
COPY --from=build /app/app.jar app.jar

ENV TZ=Asia/Seoul \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70"
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
