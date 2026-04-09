
#  СБОРКА (Builder)
# Используется образ с Maven и JDK 17 для компиляции
FROM maven:3.9.6-eclipse-temurin-17 AS builder
WORKDIR /build

# pom.xml и скачивание зависимостей
COPY pom.xml .
RUN mvn dependency:go-offline -B

# копирование исходного кода и сборка JAR
COPY src ./src
# DskipTests: пропустить тесты при сборке образа (ускоряет процесс)
# -B: batch mode — уменьшает лишний вывода логов
RUN mvn clean package -DskipTests -B


# ЗАПУСК (Runtime)
# миним образ только с JRE
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

#  создается директория для загруженных файлов (для volume)
RUN mkdir -p /app/uploads

# собранный JAR копируется из первого этапа
#    *.jar найдёт файл .jar
COPY --from=builder /build/target/*.jar app.jar

# переменные окружения
ENV SPRING_PROFILES_ACTIVE=docker \
    FILE_UPLOAD_DIR=/app/uploads \
    SERVER_PORT=8080

#  порт
EXPOSE 8080

# запуск приложения
#    -Dspring.profiles.active=docker: активирует профиль docker (если есть application-docker.properties)
ENTRYPOINT ["java", "-jar", "app.jar"]