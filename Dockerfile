# Etapa 1: Compilación con Maven y JDK 17
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app

# Copiar configuración de Maven primero para cachear dependencias
COPY pom.xml .
COPY .mvn .mvn
COPY mvnw .
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw dependency:go-offline -B

# Copiar código fuente y empaquetar omitiendo tests
COPY src ./src
RUN ./mvnw clean package -DskipTests -B

# Etapa 2: Imagen ligera de ejecución (JRE 17 Alpine)
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Crear carpeta uploads por compatibilidad con FileStorageService
RUN mkdir -p /app/uploads

# Copiar el JAR compilado desde la etapa anterior
COPY --from=build /app/target/*.jar app.jar

# Exponer puerto por defecto de Cloud Run
EXPOSE 8080

# Optimización de JVM para contenedores Serverless (512MB - 1GB RAM) y arranque rápido
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k -Djava.security.egd=file:/dev/./urandom"

ENTRYPOINT ["java", "-jar", "app.jar"]