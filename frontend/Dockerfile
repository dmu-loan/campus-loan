# 운영 배포용 프론트엔드 이미지 (docker-compose.prod.yml에서 빌드)
# 1단계: Vite로 정적 파일을 만든다. 모의 API(데모 모드)는 개발 서버에서만 동작하므로 빌드 결과에 포함되지 않는다.
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

# 2단계: Nginx가 정적 파일을 제공하고 /api 요청을 백엔드로 전달한다.
# 설정 파일(deploy/nginx/default.conf.template)은 compose에서 연결한다.
FROM nginx:1.27-alpine
COPY --from=build /app/dist /usr/share/nginx/html
