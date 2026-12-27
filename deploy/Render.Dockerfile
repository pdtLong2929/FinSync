FROM node:22-alpine AS admin
WORKDIR /admin
COPY src/admin-web/package*.json ./
RUN npm ci --no-fund --no-audit
COPY src/admin-web/ ./
RUN npm run build

FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /api
COPY src/backend/pom.xml .
COPY src/backend/src/main src/main
COPY --from=admin /admin/dist src/main/resources/static
RUN mvn -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /srv
RUN apk add --no-cache python3 py3-pip bash && python3 -m venv /venv && /venv/bin/pip install --no-cache-dir fastapi uvicorn pydantic httpx && adduser -D -u 10001 finsync
COPY --from=build /api/target/fin-sync-api-*.jar api.jar
COPY src/ai-service/app app
COPY deploy/start-render.sh .
USER 10001
ENV AI_SERVICE_URL=http://127.0.0.1:8001 SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=4 SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE=0 SERVER_TOMCAT_THREADS_MAX=16 SERVER_TOMCAT_THREADS_MIN_SPARE=2 SERVER_FORWARD_HEADERS_STRATEGY=framework SPRINGDOC_API_DOCS_ENABLED=false SPRINGDOC_SWAGGER_UI_ENABLED=false
EXPOSE 10000
CMD ["bash","start-render.sh"]
