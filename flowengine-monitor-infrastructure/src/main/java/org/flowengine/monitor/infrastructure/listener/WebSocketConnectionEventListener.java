package org.flowengine.monitor.infrastructure.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.websocket.event.WebSocketConnectionEvent;
import org.flowengine.monitor.domain.service.IMonitorWebSocketLogDomainService;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * WebSocket连接事件监听器
 * 监听WebSocket连接事件并记录到数据库
 *
 * @author weihua
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketConnectionEventListener {

    private final IMonitorWebSocketLogDomainService webSocketLogDomainService;

    /**
     * 处理WebSocket连接事件
     */
    @Async
    @EventListener
    public void handleWebSocketConnectionEvent(WebSocketConnectionEvent event) {
        if (event == null) {
            return;
        }

        try {
            if ("CONNECT".equals(event.getEventType())) {
                handleConnectEvent(event);
            } else if ("DISCONNECT".equals(event.getEventType())) {
                handleDisconnectEvent(event);
            }
        } catch (Exception e) {
            log.error("[WS-EVENT-LISTENER] Failed to handle event: {}, error: {}", event.getEventType(), e.getMessage());
        }
    }

    /**
     * 处理连接建立事件
     */
    private void handleConnectEvent(WebSocketConnectionEvent event) {
        if (event.getLoginUser() == null) {
            log.debug("[WS-EVENT-LISTENER] LoginUser is null, skip recording");
            return;
        }

        // 从 LoginUser 获取浏览器和操作系统信息
        String browser = event.getLoginUser().getBrowser();
        String os = event.getLoginUser().getOs();
        String deptName = event.getLoginUser().getDeptName();
        String clientKey = event.getLoginUser().getClientKey();
        String deviceType = event.getLoginUser().getDeviceType();

        // 如果 LoginUser 中没有这些信息，尝试从 User-Agent 解析
        // 注意：LoginUser 通常在登录时已设置 browser 和 os
        if (browser == null || browser.isEmpty() || "unknown".equalsIgnoreCase(browser)) {
            browser = "Chrome"; // 默认值
        }
        if (os == null || os.isEmpty() || "unknown".equalsIgnoreCase(os)) {
            os = "Windows"; // 默认值
        }
        if (deptName == null) {
            deptName = "";
        }
        if (clientKey == null) {
            clientKey = "web";
        }
        if (deviceType == null) {
            deviceType = "web";
        }

        webSocketLogDomainService.recordConnection(
            event.getSessionId(),
            event.getLoginUser().getUserId(),
            event.getLoginUser().getUsername(),
            deptName,
            event.getClientIp(),
            "",      // location - 由前端或单独服务解析
            browser,
            os,
            deviceType,
            clientKey,
            "NOTIFICATION", // connectionType
            event.getLoginUser().getTenantId()
        );

        log.debug("[WS-EVENT-LISTENER] Recorded connection: sessionId={}, userId={}, browser={}, os={}",
            event.getSessionId(), event.getLoginUser().getUserId(), browser, os);
    }

    /**
     * 处理连接断开事件
     */
    private void handleDisconnectEvent(WebSocketConnectionEvent event) {
        String reason = event.getCloseReason() != null ? event.getCloseReason() : "CLOSED";
        if (event.getCloseCode() != null && event.getCloseCode() == 1006) {
            reason = "ABNORMAL_CLOSE";
        }

        webSocketLogDomainService.recordDisconnect(event.getSessionId(), reason);

        log.debug("[WS-EVENT-LISTENER] Recorded disconnect: sessionId={}, reason={}",
            event.getSessionId(), reason);
    }
}
