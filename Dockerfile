# ---- build: compila o jar com o JDK 17 ----
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY . .
# bootJar gera só o jar executavel (sem o -plain.jar); -x test pula os testes,
# que precisam de banco e nao rodam no ambiente de build do deploy.
RUN chmod +x gradlew && ./gradlew clean bootJar -x test --no-daemon

# ---- run: imagem final só com o runtime ----
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar
# O Spring le a porta de ${PORT} (definido pelo Railway) via application.properties.
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
