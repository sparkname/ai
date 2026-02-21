# AI Interview Frontend Dockerfile
# 使用多阶段构建

# 阶段1: 构建
FROM node:20-alpine AS builder

LABEL maintainer="AI Interview Team"

WORKDIR /app

# 复制依赖文件
COPY package*.json ./

# 安装依赖
RUN npm ci --only=production=false

# 复制源代码
COPY . .

# 构建应用
RUN npm run build

# 阶段2: 生产环境
FROM nginx:alpine

LABEL maintainer="AI Interview Team"
LABEL version="1.0.0"
LABEL description="AI Interview Frontend Service"

# 从构建阶段复制构建产物
COPY --from=builder /app/dist /usr/share/nginx/html

# 复制 nginx 配置
COPY nginx.conf /etc/nginx/nginx.conf

# 创建非 root 用户运行 nginx
RUN chown -R nginx:nginx /usr/share/nginx/html && \
    chown -R nginx:nginx /var/cache/nginx && \
    chown -R nginx:nginx /var/log/nginx && \
    touch /var/run/nginx.pid && \
    chown -R nginx:nginx /var/run/nginx.pid

# 健康检查
HEALTHCHECK --interval=30s --timeout=10s --start-period=10s --retries=3 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:80/ || exit 1

# 暴露端口
EXPOSE 80

# 使用非 root 用户
USER nginx

# 启动 nginx
CMD ["nginx", "-g", "daemon off;"]
