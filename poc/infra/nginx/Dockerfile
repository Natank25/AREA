# Build context: the poc/ folder.
FROM node:24-alpine AS build
WORKDIR /app
COPY web/react/package.json ./
RUN npm install
COPY web/react/ ./
RUN npm run build

FROM nginxinc/nginx-unprivileged:alpine
COPY infra/nginx/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 8080
