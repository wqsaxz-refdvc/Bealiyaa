# ---------- 构建阶段 ----------
FROM node:20-alpine AS builder
WORKDIR /app

# 构建阶段使用国内镜像，避免在受限网络环境中卡住
RUN npm config set registry https://registry.npmmirror.com

COPY package*.json ./
RUN npm ci --no-audit --no-fund

COPY . .
RUN npm run build

# ---------- 运行阶段 ----------
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=builder /app/dist /usr/share/nginx/html
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
