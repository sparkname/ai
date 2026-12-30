# 单机部署说明

本文说明如何在一台中国大陆的 Linux 云主机上，用 Docker Compose 部署本系统，并由主机上的 Caddy 自动申请和续期 HTTPS 证书。

当前默认形态：

- 一台 Linux 主机
- Docker Compose 启动前端、后端、Python 语音服务和 MySQL
- 公网只开放 Caddy 的 80/443；Compose 把前端绑在 127.0.0.1:80，后端、Python、MySQL 留在内网
- 生产环境必须登录后才能面试，访客模式关闭
- 语音识别、语音合成和大模型默认走 SiliconFlow 国内接口

不要把 `.env`、数据库备份或 API Key 提交到 Git，也不要发到聊天里。

## 1. 上线前你需要准备

1. 一台可 SSH 登录的 Linux 云主机，建议 2 核 4 GB 以上，系统盘预留足够空间给镜像和 MySQL。
2. 一个已解析到该主机公网 IP 的域名。
3. 安全组或防火墙放行 22、80、443。不要放行 3306、8000、8080。
4. SiliconFlow API Key。默认识别模型是 `FunAudioLLM/SenseVoiceSmall`，也可改成 `TeleAI/TeleSpeechASR`。
5. 自行决定仓库许可证。本仓库目前没有 LICENSE 文件。

### 备案说明

在中国大陆使用域名对公网提供网站服务，通常需要完成 ICP 备案。未备案的域名可能无法解析，或被接入商阻断。本仓库和这份说明都不能代替备案。请先在主机所属云厂商完成备案，再把域名解析到这台机器。

HTTPS 证书申请也依赖域名能从公网访问到这台主机的 80/443。备案、解析和证书要按这个顺序核对。

## 2. 国内网络与镜像

大陆主机访问 Docker Hub、npm、PyPI、Maven Central 可能很慢或失败。先配置主机的 Docker 镜像加速，再按需给构建传入软件源。

### Docker 镜像加速

编辑 `/etc/docker/daemon.json`，填入你的云厂商或已有的镜像加速地址：

```json
{
  "registry-mirrors": [
    "https://mirror.ccs.tencentyun.com"
  ]
}
```

然后执行：

```bash
sudo systemctl restart docker
```

镜像地址以你的云厂商当前文档为准。上面只是示例。

### 构建时的软件源

复制 `.env.example` 为 `.env` 后，如果官方源不可用，取消这些注释：

```bash
NPM_REGISTRY=https://registry.npmmirror.com
PIP_INDEX_URL=https://pypi.tuna.tsinghua.edu.cn/simple
MAVEN_MIRROR_URL=https://maven.aliyun.com/repository/public
```

这些变量只影响镜像构建，不影响运行中的面试请求。GitHub CI 继续使用默认官方源。

## 3. 安装 Docker

以 Ubuntu 为例：

```bash
sudo apt-get update
sudo apt-get install -y ca-certificates curl
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker "$USER"
```

重新登录后确认：

```bash
docker version
docker compose version
```

## 4. 配置环境变量

```bash
git clone https://github.com/sparkname/ai.git
cd ai
cp .env.example .env
```

编辑 `.env`，至少替换这些值：

| 变量 | 要求 |
|------|------|
| `LLM_API_KEY` / `SILICONFLOW_API_KEY` | 同一个 SiliconFlow Key |
| `JWT_SECRET` | 至少 32 个字符的随机串 |
| `INTERNAL_API_TOKEN` | 至少 16 个字符的随机串 |
| `MYSQL_ROOT_PASSWORD` / `DB_PASSWORD` | 强密码 |
| `CORS_ORIGINS` | 生产域名，例如 `https://interview.example.com` |

生成随机串示例：

```bash
openssl rand -base64 48
```

生产环境保持：

```bash
STT_PROVIDER=siliconflow
STT_MODEL=FunAudioLLM/SenseVoiceSmall
LLM_BASE_URL=https://api.siliconflow.cn/v1
SILICONFLOW_BASE_URL=https://api.siliconflow.cn/v1
```

只有在你明确改用 Groq 识别时，才设置 `STT_PROVIDER=groq` 并填写 `GROQ_API_KEY`。

把 `CORS_ORIGINS` 改成最终的 HTTPS 域名。多个来源用逗号分隔。不要继续留 `http://localhost`。

## 5. 启动服务

```bash
docker compose --env-file .env up -d --build
docker compose --env-file .env ps
```

四个容器都应变成 healthy。然后在主机上检查：

```bash
curl -fsS http://127.0.0.1/ 
curl -fsS http://127.0.0.1/actuator/health/liveness
```

前端由 Nginx 反代后端。前端只监听本机 `127.0.0.1:80`，请在主机上用上面的 curl 检查。正式对用户开放前，应通过 Caddy 提供 HTTPS 域名。

## 6. 用 Caddy 自动配置 HTTPS

Compose 把前端发布在主机 `127.0.0.1:80`，不对公网直接开放。Caddy 负责 80/443，并自动申请证书。

安装 Caddy 后，写入 `/etc/caddy/Caddyfile`：

```caddy
interview.example.com {
    encode gzip
    reverse_proxy 127.0.0.1:80
}
```

把域名换成你的备案域名，然后：

```bash
sudo systemctl reload caddy
```

Caddy 会处理证书申请和续期，并把真实客户端地址写入 `X-Forwarded-For`。前端 Nginx 只接受来自本机反代的这个地址，再交给后端做登录和注册限流。不要把前端 80 端口改回对公网开放，否则客户端可以伪造该地址。

启用 HTTPS 后：

1. 确认 `CORS_ORIGINS=https://interview.example.com`
2. 执行 `docker compose --env-file .env up -d`
3. 用浏览器打开 `https://interview.example.com`，注册并登录

麦克风录音需要安全上下文。对公网用户应使用 HTTPS，不要长期停留在 `http://公网IP`。

## 7. 健康检查

存活检查只确认进程还在，不访问 SiliconFlow 或其他外部模型接口：

| 服务 | 存活检查 | 就绪检查 |
|------|----------|----------|
| 前端 | `GET /` | 同左 |
| 后端 | `GET /actuator/health/liveness` | `GET /actuator/health/readiness`，包含数据库 |
| Python | `GET /health/live` | `GET /health/ready`，检查配置和外部语音接口 |

容器健康检查使用存活接口。外部模型短暂失败时，不应把整个容器判死。排查识别、合成或密钥问题时，再查看就绪检查。

Python 的 8000 端口默认不发布到主机。如需在容器内查看：

```bash
docker compose --env-file .env exec python-service python -c "import httpx; print(httpx.get('http://127.0.0.1:8000/health/live').json())"
```

## 8. 备份

面试数据在 MySQL 卷 `ai-interview-mysql-data` 中。建议每天备份，并把备份文件拷到主机之外。

```bash
mkdir -p backups
docker compose --env-file .env exec -T mysql \
  mysqldump -u root -p"$MYSQL_ROOT_PASSWORD" --single-transaction --routines --triggers ai_interview \
  > "backups/ai_interview_$(date +%F).sql"
```

从 `.env` 读取密码时，先在当前 shell 执行 `set -a && source .env && set +a`。不要把备份 SQL 提交到 Git。

恢复前先停写流量，再导入：

```bash
docker compose --env-file .env exec -T mysql \
  mysql -u root -p"$MYSQL_ROOT_PASSWORD" ai_interview < backups/ai_interview_YYYY-MM-DD.sql
```

## 9. 升级

```bash
# 1. 先备份数据库
# 2. 拉取将要发布的代码
git fetch origin
git checkout <准备发布的分支或标签>
git pull

# 3. 重新构建并启动
docker compose --env-file .env up -d --build

# 4. 核对容器状态和登录
docker compose --env-file .env ps
```

后端启动时会执行 Flyway 迁移。升级前必须先有可恢复的数据库备份。

## 10. 回滚

如果新版本无法登录或无法面试：

```bash
# 回到上一份已验证的代码
git checkout <上一份可用提交>

# 用旧代码重新构建
docker compose --env-file .env up -d --build
```

如果新版本已经执行了不兼容的数据库迁移，仅回滚代码不够，需要同时恢复升级前的数据库备份。因此每次升级前都要先备份。

回滚后再次检查：

```bash
docker compose --env-file .env ps
curl -I https://interview.example.com
```

## 11. 上线核对清单

- [ ] 域名已备案，并解析到这台主机
- [ ] 安全组只开放必要端口
- [ ] `.env` 中的密钥和密码都已替换，且未提交到 Git
- [ ] `CORS_ORIGINS` 已改成 HTTPS 域名
- [ ] `docker compose ps` 中四个服务均为 healthy
- [ ] Caddy 已签发证书，浏览器打开的是 HTTPS
- [ ] 可以注册、登录、退出
- [ ] 错误密码会提示“用户名或密码错误”
- [ ] 登录后能进入面试配置页
- [ ] 完成至少一轮问答后能看到评估
- [ ] 刷新或重新登录后仍能打开历史记录
- [ ] 已做一次数据库备份，并确认备份文件能找到
- [ ] 已记录当前发布的 Git 提交，便于回滚

## 12. 本期明确不做的事项

- 密码重置
- Prometheus 监控大盘
- 由本仓库替你选择或添加许可证

这些不影响按本文完成单机 HTTPS 部署，但正式对更多用户开放前，你仍需自行决定许可证，并用真实 SiliconFlow Key 做一次完整人工验收。
