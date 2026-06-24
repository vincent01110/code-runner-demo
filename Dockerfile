FROM eclipse-temurin:21-jre-slim
RUN useradd -m sandbox
USER sandbox
WORKDIR /code