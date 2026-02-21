// composables/useWebSocket.ts - WebSocket 连接管理
import { ref, onUnmounted, type Ref } from 'vue';

export interface UseWebSocketOptions {
  maxReconnectAttempts?: number;
  reconnectInterval?: number;
  heartbeatInterval?: number;
  onMessage?: (data: any) => void;
  onBinaryMessage?: (data: Blob) => void;
  onConnected?: () => void;
  onDisconnected?: () => void;
  onError?: (error: string) => void;
}

export function useWebSocket(baseUrl: string, options: UseWebSocketOptions = {}) {
  const {
    maxReconnectAttempts = 5,
    reconnectInterval = 1000,
    heartbeatInterval = 30000,
    onMessage,
    onBinaryMessage,
    onConnected,
    onDisconnected,
    onError
  } = options;

  const ws: Ref<WebSocket | null> = ref(null);
  const isConnected = ref(false);
  const error = ref<string | null>(null);
  const reconnectAttempts = ref(0);
  
  let heartbeatTimer: number | null = null;
  let reconnectTimer: number | null = null;
  let currentToken: string | null = null;

  // 启动心跳
  function startHeartbeat() {
    stopHeartbeat();
    heartbeatTimer = window.setInterval(() => {
      if (ws.value && ws.value.readyState === WebSocket.OPEN) {
        ws.value.send(JSON.stringify({ type: 'ping' }));
      }
    }, heartbeatInterval);
  }

  // 停止心跳
  function stopHeartbeat() {
    if (heartbeatTimer) {
      clearInterval(heartbeatTimer);
      heartbeatTimer = null;
    }
  }

  // 停止重连计时器
  function stopReconnect() {
    if (reconnectTimer) {
      clearTimeout(reconnectTimer);
      reconnectTimer = null;
    }
  }

  // 连接 WebSocket
  function connect(token: string) {
    currentToken = token;
    error.value = null;
    
    try {
      // 如果已有连接，先关闭
      if (ws.value) {
        ws.value.close();
      }
      
      ws.value = new WebSocket(`${baseUrl}?token=${token}`);
      
      ws.value.onopen = () => {
        console.log('✅ WebSocket 已连接');
        isConnected.value = true;
        reconnectAttempts.value = 0;
        error.value = null;
        startHeartbeat();
        onConnected?.();
      };
      
      ws.value.onmessage = async (event) => {
        if (event.data instanceof Blob) {
          // 收到二进制音频数据
          onBinaryMessage?.(event.data);
        } else {
          // 收到 JSON 消息
          try {
            const data = JSON.parse(event.data);
            // 处理 pong 心跳响应
            if (data.type === 'pong') {
              return;
            }
            onMessage?.(data);
          } catch (e) {
            console.error('解析消息失败:', e);
          }
        }
      };
      
      ws.value.onclose = (event) => {
        console.log('👋 WebSocket 已关闭', event.code, event.reason);
        isConnected.value = false;
        stopHeartbeat();
        onDisconnected?.();
        
        // 非正常关闭且未超过最大重连次数时，尝试重连
        if (!event.wasClean && reconnectAttempts.value < maxReconnectAttempts && currentToken) {
          const delay = Math.min(
            reconnectInterval * Math.pow(2, reconnectAttempts.value),
            30000
          );
          error.value = `连接断开，${Math.round(delay / 1000)}秒后重试...`;
          
          reconnectTimer = window.setTimeout(() => {
            reconnectAttempts.value++;
            console.log(`🔄 尝试重连 (${reconnectAttempts.value}/${maxReconnectAttempts})`);
            if (currentToken) {
              connect(currentToken);
            }
          }, delay);
        } else if (reconnectAttempts.value >= maxReconnectAttempts) {
          error.value = '连接失败，请刷新页面重试';
          onError?.('连接失败，已超过最大重试次数');
        }
      };
      
      ws.value.onerror = () => {
        console.error('❌ WebSocket 错误');
        error.value = '连接出错，正在重试...';
        onError?.('WebSocket 连接错误');
      };
      
    } catch (e) {
      error.value = '无法建立连接';
      onError?.('无法建立 WebSocket 连接');
    }
  }

  // 发送消息
  function send(data: string | Blob | object) {
    if (ws.value && ws.value.readyState === WebSocket.OPEN) {
      if (typeof data === 'object' && !(data instanceof Blob)) {
        ws.value.send(JSON.stringify(data));
      } else {
        ws.value.send(data as string | Blob);
      }
      return true;
    }
    return false;
  }

  // 断开连接
  function disconnect() {
    stopHeartbeat();
    stopReconnect();
    currentToken = null;
    reconnectAttempts.value = 0;
    
    if (ws.value) {
      ws.value.close();
      ws.value = null;
    }
  }

  // 组件卸载时清理
  onUnmounted(() => {
    disconnect();
  });

  return {
    ws,
    isConnected,
    error,
    reconnectAttempts,
    connect,
    send,
    disconnect
  };
}
