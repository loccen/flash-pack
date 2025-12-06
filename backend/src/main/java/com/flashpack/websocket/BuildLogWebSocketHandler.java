package com.flashpack.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 构建日志 WebSocket 处理器
 * 
 * 用于实时推送 Docker 构建日志到前端
 */
@Slf4j
@Component
public class BuildLogWebSocketHandler extends TextWebSocketHandler {

    /**
     * 存储所有连接的 WebSocket 会话
     * Key: appUuid, Value: WebSocketSession
     */
    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        // 从 URI 中提取 appUuid
        String appUuid = extractAppUuid(session);
        if (appUuid != null) {
            sessions.put(appUuid, session);
            log.info("WebSocket 连接建立: appUuid={}, sessionId={}", appUuid, session.getId());

            // 发送欢迎消息
            session.sendMessage(new TextMessage("[FlashPack] 已连接到构建日志服务"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        String appUuid = extractAppUuid(session);
        if (appUuid != null) {
            sessions.remove(appUuid);
            log.info("WebSocket 连接关闭: appUuid={}, status={}", appUuid, status);
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        // 可以接收前端发送的控制消息（如取消构建）
        String payload = message.getPayload();
        log.debug("收到消息: {}", payload);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        String appUuid = extractAppUuid(session);
        log.error("WebSocket 传输错误: appUuid={}", appUuid, exception);
        sessions.remove(appUuid);
    }

    /**
     * 向指定应用的客户端发送消息
     */
    public void sendMessage(String appUuid, String message) {
        WebSocketSession session = sessions.get(appUuid);
        if (session != null && session.isOpen()) {
            try {
                session.sendMessage(new TextMessage(message));
            } catch (IOException e) {
                log.error("发送 WebSocket 消息失败: appUuid={}", appUuid, e);
            }
        }
    }

    /**
     * 向所有连接的客户端广播消息
     */
    public void broadcast(String message) {
        sessions.forEach((appUuid, session) -> {
            if (session.isOpen()) {
                try {
                    session.sendMessage(new TextMessage(message));
                } catch (IOException e) {
                    log.error("广播消息失败: appUuid={}", appUuid, e);
                }
            }
        });
    }

    /**
     * 从会话 URI 中提取 appUuid
     */
    private String extractAppUuid(WebSocketSession session) {
        String uri = session.getUri().toString();
        // 期望格式: /ws/build/{appUuid}
        String[] parts = uri.split("/");
        if (parts.length >= 3) {
            return parts[parts.length - 1];
        }
        return null;
    }

    /**
     * 检查是否有活跃连接
     */
    public boolean hasActiveConnection(String appUuid) {
        WebSocketSession session = sessions.get(appUuid);
        return session != null && session.isOpen();
    }

    /**
     * 获取当前活跃连接数
     */
    public int getActiveConnectionCount() {
        return (int) sessions.values().stream().filter(WebSocketSession::isOpen).count();
    }
}
