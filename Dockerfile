FROM eclipse-temurin:17-jdk
WORKDIR /app
COPY src/ ./src/
COPY web/ ./web/
RUN mkdir -p /app/data && javac --add-modules jdk.httpserver -encoding UTF-8 -d /app/out src/StudyPlanner.java
ENV PORT=8080
EXPOSE 8080
CMD ["java", "--add-modules", "jdk.httpserver", "-cp", "/app/out", "StudyPlanner"]
