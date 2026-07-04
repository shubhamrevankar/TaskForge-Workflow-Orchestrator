FROM node:22-alpine AS dependencies
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci

FROM node:22-alpine AS build
WORKDIR /app
ARG NEXT_PUBLIC_TASKFORGE_API_URL=http://localhost:8080/api/v1
ENV NEXT_PUBLIC_TASKFORGE_API_URL=$NEXT_PUBLIC_TASKFORGE_API_URL
COPY --from=dependencies /app/node_modules ./node_modules
COPY . .
RUN npm run build

FROM node:22-alpine AS runtime
ENV NODE_ENV=production
ENV PORT=3000
RUN addgroup -S taskforge && adduser -S taskforge -G taskforge
WORKDIR /app
COPY --from=build --chown=taskforge:taskforge /app/.next/standalone ./
COPY --from=build --chown=taskforge:taskforge /app/.next/static ./.next/static
USER taskforge
EXPOSE 3000
CMD ["node", "server.js"]
