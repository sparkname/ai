# AI 面试官 — 前端

Vue 3 + TypeScript + Vite 构建的面试客户端，负责录音、WebSocket 通信和评估结果展示。

## 技术栈

| 依赖 | 版本 | 用途 |
|------|------|------|
| Vue 3 | 3.5+ | 响应式 UI 框架 |
| TypeScript | 5.9 | 类型安全 |
| Pinia | 3.0 | 全局状态管理 |
| Vite | 7.x | 构建工具 |
| Vitest | 1.2 | 单元测试 |
| Playwright | 1.40 | E2E 测试 |

## 开发启动

```bash
npm install
npm run dev
# 访问 http://localhost:5173
```

> 确保后端（8080）和 Python 服务（8000）已经启动，前端 dev server 会自动代理 `/api` 和 `/ws`。

## 常用命令

| 命令 | 说明 |
|------|------|
| `npm run dev` | 启动开发服务器（热更新） |
| `npm run build` | TypeScript 检查 + 生产构建 |
| `npm run preview` | 预览生产构建产物 |
| `npm run test` | 运行单元测试（watch 模式） |
| `npm run test:run` | 单次运行单元测试 |
| `npm run test:coverage` | 生成测试覆盖率报告 |
| `npm run test:e2e` | 运行 Playwright E2E 测试 |
| `npm run test:e2e:ui` | 以 UI 界面运行 E2E 测试 |

## 目录结构

```
src/
├── App.vue                  # 根组件，认证路由守卫
├── main.ts                  # 应用入口
├── auth.ts                  # 响应式认证状态单例
├── api.ts                   # REST API 客户端
├── types/
│   └── interview.ts         # 所有 TS 类型定义 + 常量
├── stores/
│   └── interview.ts         # Pinia Store（面试状态）
├── composables/
│   ├── useWebSocket.ts      # WS 连接 + 心跳 + 自动重连
│   ├── useAudioRecorder.ts  # 麦克风录音 + VAD 静默检测
│   ├── useAudioPlayer.ts    # 音频播放管理
│   ├── useAudioCompressor.ts# 音频降采样（16kHz WAV）
│   └── useKeyboard.ts       # 键盘快捷键（Space/Esc/Ctrl+Enter）
└── components/
    ├── Login.vue            # 登录 / 注册表单
    ├── common/
    │   ├── ErrorBoundary.vue
    │   └── LoadingOverlay.vue
    └── interview/           # 面试功能组件
        ├── InterviewRoom.vue    # 主容器
        ├── InterviewConfig.vue  # 配置面板（方向/公司）
        ├── InterviewHeader.vue  # 顶栏
        ├── MessageList.vue      # 消息列表
        ├── MessageItem.vue      # 单条消息
        ├── RecordButton.vue     # 录音 / 打断按钮
        ├── StatusIndicator.vue  # 7 种状态圆点
        ├── AudioVisualizer.vue  # Canvas 波形可视化
        └── EvaluationResult.vue # 评估结果展示
```

## 快捷键

| 快捷键 | 功能 |
|--------|------|
| `Space` | 开始 / 停止录音 |
| `Escape` | 打断 AI 语音 |
| `Ctrl + Enter` | 结束面试 |

## 构建产物

```bash
npm run build
# 产物输出至 dist/，可配合 nginx.conf 部署
```

