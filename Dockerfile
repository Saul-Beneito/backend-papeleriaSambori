# Imagen del backend para Google Cloud Run.
# 1) Compila el proyecto con Maven; 2) lo ejecuta con Java 21 y LibreOffice (para contar páginas de Word).

FROM eclipse-temurin:21-jdk-noble AS compilacion
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src/ src/
RUN ./mvnw -q -B package -DskipTests && cp target/*.jar app.jar

FROM eclipse-temurin:21-jre-noble
RUN apt-get update \
    && apt-get install -y --no-install-recommends libreoffice-writer-nogui fonts-dejavu fonts-liberation \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --create-home --uid 10001 tienda
WORKDIR /app
COPY --from=compilacion /app/app.jar app.jar
USER tienda
# LibreOffice necesita una carpeta personal en la que pueda escribir.
ENV HOME=/home/tienda \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
