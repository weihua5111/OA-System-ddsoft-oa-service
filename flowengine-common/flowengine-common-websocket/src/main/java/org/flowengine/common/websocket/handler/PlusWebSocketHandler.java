package org.flowengine.common.websocket.handler;

import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.websocket.dto.WebSocketMessageDto;
import org.flowengine.common.websocket.event.WebSocketConnectionEvent;
import org.flowengine.common.websocket.holder.WebSocketSessionHolder;
import org.flowengine.common.websocket.limiter.WebSocketConnectionLimiter;
import org.flowengine.common.websocket.monitor.WebSocketMonitor;
import org.flowengine.common.websocket.utils.ServerIdUtils;
import org.flowengine.common.websocket.utils.WebSocketUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import static org.flowengine.common.websocket.constant.WebSocketConstants.INSTANCE_ID_KEY;
import static org.flowengine.common.websocket.constant.WebSocketConstants.LOGIN_USER_KEY;

/**
 * WebSocketHandler 实现类
 *
 * @author zendwang
 */
@Slf4j
public class PlusWebSocketHandler extends AbstractWebSocketHandler {

    private ApplicationEventPublisher eventPublisher;

    /**
     * 设置事件发布器
     */
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    /**
     * 发布连接事件
     */
    private void publishConnectionEvent(String sessionId, LoginUser loginUser, String clientIp) {
        try {
            if (eventPublisher != null) {
                eventPublisher.publishEvent(WebSocketConnectionEvent.connect(sessionId, loginUser, clientIp));
            }
        } catch (Exception e) {
            log.debug("[WS-LOG] Failed to publish connection event: {}", e.getMessage());
        }
    }

    /**
     * 发布断开连接事件
     */
    private void publishDisconnectEvent(String sessionId, LoginUser loginUser, String clientIp, int closeCode, String closeReason) {
        try {
            if (eventPublisher != null) {
                eventPublisher.publishEvent(WebSocketConnectionEvent.disconnect(sessionId, loginUser, clientIp, closeCode, closeReason));
            }
        } catch (Exception e) {
            log.debug("[WS-LOG] Failed to publish disconnect event: {}", e.getMessage());
        }
    }

    /**
     * 连接成功后
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        LoginUser loginUser = (LoginUser) session.getAttributes().get(LOGIN_USER_KEY);
        if (ObjectUtil.isNull(loginUser)) {
            session.close(CloseStatus.BAD_DATA);
            log.info("[connect] invalid token received. sessionId: {}", session.getId());
            return;
        }
        String instanceId = session.getAttributes().get(INSTANCE_ID_KEY) instanceof String s ? s : "";
        if (instanceId.isBlank()) {
            instanceId = UUID.randomUUID().toString();
            session.getAttributes().put(INSTANCE_ID_KEY, instanceId);
        }
        String serverId = ServerIdUtils.getServerId();
        String clientIp = session.getAttributes().get("clientIp") instanceof String ip ? ip : "unknown";
        
        // 20250515-陈伟华-连接建立成功，增加限流计数
        WebSocketConnectionLimiter.onConnectionEstablished(loginUser.getUserId(), clientIp);
        WebSocketMonitor.recordConnect();
        
        // 发布连接事件
        publishConnectionEvent(session.getId(), loginUser, clientIp);
        
        WebSocketSession decorated = new ConcurrentWebSocketSessionDecorator(session, 10 * 1000, 64000);
        WebSocketSessionHolder.addSession(loginUser.getUserId(), instanceId, decorated, serverId);
        WebSocketUtils.registerSessionRoute(loginUser.getUserId(), instanceId, serverId);
        log.info("[connect] sessionId: {}, userId: {}, userType: {}, instanceId: {}, serverId: {}, limiter: {}, monitor: {}",
            session.getId(), loginUser.getUserId(), loginUser.getUserType(), instanceId, serverId,
            WebSocketConnectionLimiter.getStats(), WebSocketMonitor.getStats());
        
        // 20260526-新增：发送所有在线用户列表给新连接的用户（包含自己）
        sendOnlineUsersList(loginUser, decorated);
        
        // 20260526-新增：通知其他已在线的用户，有新用户上线
        notifyOthersOfNewUser(loginUser);
    }
    
    /**
     * 20260526-新增：通知其他已在线的用户，有新用户上线
     */
    private void notifyOthersOfNewUser(LoginUser loginUser) {
        try {
            String userIdStr = String.valueOf(loginUser.getUserId());
            String onlineMsg = String.format("{\"type\":\"user_login\",\"userid\":\"%s\",\"content\":\"online\"}", userIdStr);
            
            for (Long onlineUserId : WebSocketSessionHolder.getSessionsAll()) {
                if (onlineUserId.longValue() == loginUser.getUserId().longValue()) continue;
                
                List<WebSocketSession> sessions = WebSocketSessionHolder.getSessionsForUser(onlineUserId);
                for (WebSocketSession targetSession : sessions) {
                    try {
                        if (targetSession != null && targetSession.isOpen()) {
                            targetSession.sendMessage(new TextMessage(onlineMsg));
                        }
                    } catch (Exception e) {
                        log.warn("[PlusWS] 通知用户{}新用户上线失败: {}", onlineUserId, e.getMessage());
                    }
                }
            }
            log.info(">>>> [PlusWS] 已通知其他用户，用户{}上线", userIdStr);
        } catch (Exception e) {
            log.error("[PlusWS] 通知其他用户上线失败: {}", e.getMessage());
        }
    }
    
    /**
     * 20260526-新增：发送所有在线用户列表给指定用户
     */
    private void sendOnlineUsersList(LoginUser loginUser, WebSocketSession session) {
        try {
            String userIdStr = String.valueOf(loginUser.getUserId());
            
            // 1. 发送自己的在线状态
            String selfOnlineMsg = String.format("{\"type\":\"user_login\",\"userid\":\"%s\",\"content\":\"online\"}", userIdStr);
            session.sendMessage(new TextMessage(selfOnlineMsg));
            log.info(">>>> [PlusWS] Step1: 发送自身在线状态给用户{}", userIdStr);
            
            // 2. 发送所有其他在线用户
            int otherCount = 0;
            for (Long onlineUserId : WebSocketSessionHolder.getSessionsAll()) {
                if (onlineUserId.longValue() == loginUser.getUserId().longValue()) continue;
                String msg = String.format("{\"type\":\"user_login\",\"userid\":\"%s\",\"content\":\"online\"}", onlineUserId);
                session.sendMessage(new TextMessage(msg));
                otherCount++;
            }
            
            log.info(">>>> [PlusWS] Step2: 已向用户{}发送在线用户列表(共{}个在线用户)", userIdStr, otherCount + 1);
        } catch (Exception e) {
            log.error("[PlusWS] 发送在线用户列表失败: {}", e.getMessage());
        }
    }

    /**
     * 处理接收到的文本消息
     *
     * @param session WebSocket会话
     * @param message 接收到的文本消息
     * @throws Exception 处理消息过程中可能抛出的异常
     */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        // 从WebSocket会话中获取登录用户信息
        LoginUser loginUser = (LoginUser) session.getAttributes().get(LOGIN_USER_KEY);
        String instanceId = session.getAttributes().get(INSTANCE_ID_KEY) instanceof String s ? s : "";

        // 更新心跳时间
        WebSocketSessionHolder.updateHeartbeat(loginUser.getUserId(), instanceId);
        
        // 记录消息接收
        WebSocketMonitor.recordMessageReceived();

        // 创建WebSocket消息DTO对象
        WebSocketMessageDto webSocketMessageDto = new WebSocketMessageDto();
        webSocketMessageDto.setSessionKeys(List.of(loginUser.getUserId()));
        webSocketMessageDto.setMessage(message.getPayload());
        WebSocketUtils.publishMessage(webSocketMessageDto);
    }

    /**
     * 处理接收到的二进制消息
     *
     * @param session WebSocket会话
     * @param message 接收到的二进制消息
     * @throws Exception 处理消息过程中可能抛出的异常
     */
    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) throws Exception {
        super.handleBinaryMessage(session, message);
    }

    /**
     * 处理接收到的Pong消息（心跳监测）
     *
     * @param session WebSocket会话
     * @param message 接收到的Pong消息
     * @throws Exception 处理消息过程中可能抛出的异常
     */
    @Override
    protected void handlePongMessage(WebSocketSession session, PongMessage message) throws Exception {
        LoginUser loginUser = (LoginUser) session.getAttributes().get(LOGIN_USER_KEY);
        String instanceId = session.getAttributes().get(INSTANCE_ID_KEY) instanceof String s ? s : "";
        if (loginUser != null) {
            WebSocketSessionHolder.updateHeartbeat(loginUser.getUserId(), instanceId);
            log.debug("[heartbeat] userId: {}, instanceId: {}", loginUser.getUserId(), instanceId);
        }
        // 20250515-陈伟华-不再回复 Pong，改为由定时任务主动发送 Ping
    }



    /**
     * 处理WebSocket传输错误
     * 20250515-陈伟华-增强：主动关闭异常连接并清理资源
     *
     * @param session   WebSocket会话
     * @param exception 发生的异常
     * @throws Exception 处理过程中可能抛出的异常
     */
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        LoginUser loginUser = (LoginUser) session.getAttributes().get(LOGIN_USER_KEY);
        String instanceId = session.getAttributes().get(INSTANCE_ID_KEY) instanceof String s ? s : "";
        String clientIp = session.getAttributes().get("clientIp") instanceof String ip ? ip : "unknown";
        
        String userId = loginUser != null ? String.valueOf(loginUser.getUserId()) : "unknown";
        
        // 20260526-优化：Connection reset 等常见网络错误只打印简洁日志，不打印堆栈
        String exMsg = exception.getMessage();
        boolean isCommonNetworkError = exMsg != null && (
            exMsg.contains("Connection reset") ||
            exMsg.contains("Connection closed") ||
            exMsg.contains("Broken pipe") ||
            exMsg.contains("Socket closed")
        );
        
        if (isCommonNetworkError) {
            log.info("[WS断开] sessionId={}, userId={}, instanceId={}", 
                session.getId(), userId, instanceId);
        } else {
            log.warn("[WS错误] sessionId={}, userId={}, instanceId={}, msg={}", 
                session.getId(), userId, instanceId, exMsg, exception);
        }
        
        // 记录传输错误
        WebSocketMonitor.recordTransportError();
        
        // 主动关闭异常连接
        try {
            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }
        } catch (Exception e) {
            log.debug("[WS] 关闭异常连接失败: {}", e.getMessage());
        }
        
        // 清理会话映射和限流计数
        if (loginUser != null && !instanceId.isBlank()) {
            WebSocketSessionHolder.removeSession(loginUser.getUserId(), instanceId);
            WebSocketUtils.removeSessionRoute(loginUser.getUserId(), instanceId);
            WebSocketConnectionLimiter.onConnectionClosed(loginUser.getUserId(), clientIp);
            // 发布断开事件
            publishDisconnectEvent(session.getId(), loginUser, clientIp, CloseStatus.SERVER_ERROR.getCode(), "TRANSPORT_ERROR");
        }
    }

    /**
     * 在WebSocket连接关闭后执行清理操作
     *
     * @param session WebSocket会话
     * @param status  关闭状态信息
     */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        LoginUser loginUser = (LoginUser) session.getAttributes().get(LOGIN_USER_KEY);
        if (ObjectUtil.isNull(loginUser)) {
            log.info("[disconnect] invalid token received. sessionId: {}", session.getId());
            return;
        }
        String instanceId = session.getAttributes().get(INSTANCE_ID_KEY) instanceof String s ? s : "";
        String clientIp = session.getAttributes().get("clientIp") instanceof String ip ? ip : "unknown";

        String userIdStr = String.valueOf(loginUser.getUserId());

        WebSocketSessionHolder.removeSession(loginUser.getUserId(), instanceId);
        WebSocketUtils.removeSessionRoute(loginUser.getUserId(), instanceId);

        // 20250515-陈伟华-连接关闭，减少限流计数
        WebSocketConnectionLimiter.onConnectionClosed(loginUser.getUserId(), clientIp);
        WebSocketMonitor.recordDisconnect();

        // 发布断开事件
        publishDisconnectEvent(session.getId(), loginUser, clientIp, status.getCode(), status.getReason());
        
        log.info("[disconnect] sessionId: {}, userId: {}, userType: {}, instanceId: {}, status: {}, limiter: {}, monitor: {}",
            session.getId(), loginUser.getUserId(), loginUser.getUserType(), instanceId, status,
            WebSocketConnectionLimiter.getStats(), WebSocketMonitor.getStats());
        
        // 20260526-新增：如果用户还有其他连接（同一用户多标签页），不广播下线
        if (WebSocketSessionHolder.existSession(loginUser.getUserId())) {
            log.info("[disconnect] 用户{}还有其他活跃连接，跳过下线广播", userIdStr);
            return;
        }
        
        // 20260526-新增：广播用户下线状态给其他在线用户
        broadcastOfflineStatus(userIdStr);
    }
    
    /**
     * 20260526-新增：广播用户下线状态给所有在线用户
     */
    private void broadcastOfflineStatus(String userIdStr) {
        try {
            String offlineMsg = String.format("{\"type\":\"user_login\",\"userid\":\"%s\",\"content\":\"offline\"}", userIdStr);
            
            for (Long onlineUserId : WebSocketSessionHolder.getSessionsAll()) {
                if (onlineUserId.toString().equals(userIdStr)) continue;
                
                // 获取该用户的所有会话（可能有多个标签页）
                List<WebSocketSession> sessions = WebSocketSessionHolder.getSessionsForUser(onlineUserId);
                for (WebSocketSession targetSession : sessions) {
                    try {
                        if (targetSession != null && targetSession.isOpen()) {
                            targetSession.sendMessage(new TextMessage(offlineMsg));
                        }
                    } catch (Exception e) {
                        log.warn("[PlusWS] 发送下线消息给用户{}失败: {}", onlineUserId, e.getMessage());
                    }
                }
            }
            log.info(">>>> [PlusWS] 已广播用户{}下线状态", userIdStr);
        } catch (Exception e) {
            log.error("[PlusWS] 广播下线状态失败: {}", e.getMessage());
        }
    }

    /**
     * 指示处理程序是否支持接收部分消息
     *
     * @return 如果支持接收部分消息，则返回true；否则返回false
     */
    @Override
    public boolean supportsPartialMessages() {
        return false;
    }

}
