# Stage 1: Build static bundle
FROM node:26-alpine AS build
WORKDIR /app

COPY package.json package-lock.json* ./
RUN npm ci

COPY tsconfig.json vite.config.ts index.html ./
COPY src/ src/
RUN npm run build

# Stage 2: Unprivileged Nginx runtime
FROM nginxinc/nginx-unprivileged:1.31-alpine AS runtime
# Pull in Alpine security fixes released after the base image was built,
# then drop back to the unprivileged nginx user (uid 101).
USER root
RUN apk upgrade --no-cache
USER 101
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/healthz || exit 1
