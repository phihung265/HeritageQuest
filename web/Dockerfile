FROM node:22-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci --no-audit --no-fund
COPY tsconfig.json index.html vite.config.mjs ./
COPY images images
COPY src src
COPY public public
ARG VITE_DEMO_GPS=false
RUN npm run build
FROM nginx:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --chmod=755 wait-for-api.sh /docker-entrypoint.d/40-wait-for-api.sh
COPY --from=build /app/dist /usr/share/nginx/html
