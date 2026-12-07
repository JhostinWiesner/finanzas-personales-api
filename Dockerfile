# Compila con el Maven Wrapper y ejecuta el WAR con un JRE. Pensado para el plan gratis de Render (512 MB).
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY mvnw pom.xml ./
COPY .mvn .mvn
# mvnw está en git sin permiso de ejecución.
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src src
RUN ./mvnw -B -q clean package -Dmaven.test.skip=true

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --no-create-home appuser
COPY --from=build /app/target/finanzas-personales.war app.war
USER appuser
# El perfil por defecto de la aplicación es dev (H2 y cuentas de demo): la imagen debe fijar prod.
ENV SPRING_PROFILES_ACTIVE=prod
# TieredStopAtLevel=1 reduce a la mitad el arranque con poca CPU, a cambio de menos rendimiento sostenido.
# Se puede sobrescribir al ejecutar el contenedor, sin reconstruir la imagen.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=50 -XX:MaxMetaspaceSize=160m -XX:+UseSerialGC -Xss512k -XX:+ExitOnOutOfMemoryError -XX:TieredStopAtLevel=1"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.war"]
