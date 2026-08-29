package org.flowengine.common.websocket.event;

import lombok.Data;
import org.flowengine.common.core.domain.model.LoginUser;

import java.io.Serial;
import java.io.Serializable;

/**
 * WebSocket连接事件
 *
 * @author weihua
 */
@Data
public class WebSocketConnectionEvent implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 事件类型: CONNECT, DISCONNECT
     */
    private String eventType;

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 登录用户信息
     */
    private LoginUser loginUser;

    /**
     * 客户端IP
     */
    private String clientIp;

    /**
     * 关闭状态码
     */
    private Integer closeCode;

    /**
     * 关闭原因
     */
    private String closeReason;

    /**
     * 连接时间
     */
    private long connectTime;

    /**
     * 断开时间
     */
    private long disconnectTime;

    public static WebSocketConnectionEvent connect(String sessionId, LoginUser loginUser, String clientIp) {
        WebSocketConnectionEvent event = new WebSocketConnectionEvent();
        event.setEventType("CONNECT");
        event.setSessionId(sessionId);
        event.setLoginUser(loginUser);
        event.setClientIp(clientIp);
        event.setConnectTime(System.currentTimeMillis());
        return event;
    }

    public static WebSocketConnectionEvent disconnect(String sessionId, LoginUser loginUser, String clientIp, int closeCode, String closeReason) {
        WebSocketConnectionEvent event = new WebSocketConnectionEvent();
        event.setEventType("DISCONNECT");
        event.setSessionId(sessionId);
        event.setLoginUser(loginUser);
        event.setClientIp(clientIp);
        event.setCloseCode(closeCode);
        event.setCloseReason(closeReason);
        event.setDisconnectTime(System.currentTimeMillis());
        return event;
    }
}
