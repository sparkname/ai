# AI Interview Frontend Dockerfile
# 多阶段构建；运行阶段使用非 root 的 unprivileged Nginx，监听 8080

FROM node:22-alpine AS builder

# 国内构建可传入镜像，例如 https://registry.npmmirror.com
ARG NPM_REGISTRY=https://registry.npmjs.org

WORKDIR /app

COPY package*.json ./
# lockfile 里的下载地址可能指向 npmmirror。按构建参数改写后再安装，镜像源开关才会生效。
RUN registry="${NPM_REGISTRY%/}" \
    && sed -i "s#https://registry.npmmirror.com#${registry}#g; s#https://registry.npmjs.org#${registry}#g" package-lock.json \
    && npm ci --registry="$NPM_REGISTRY"

COPY . .
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.27-alpine

LABEL maintainer="AI Interview Team"
LABEL version="1.0.0"
LABEL description="AI Interview Frontend Service"

COPY --from=builder /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf

HEALTHCHECK --interval=30s --timeout=10s --start-period=10s --retries=3 \
    CMD wget --no-verbose --tries=1 --spider http://127.0.0.1:8080/ || exit 1

EXPOSE 8080
