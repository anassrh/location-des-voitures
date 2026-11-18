FROM node:24-bookworm-slim AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:stable-alpine
ENV API_UPSTREAM=host.docker.internal:8081
COPY nginx.conf /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist/autoloc/browser/ /usr/share/nginx/html/
EXPOSE 80
