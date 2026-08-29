package org.flowengine.common.websocket.listener;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.websocket.utils.WebSocketUtils;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class WebSocketShutdownListener {

    @EventListener
    public void onContextClosed(ContextClosedEvent event) {
        WebSocketUtils.markShuttingDown();
        log.info("WebSocket进入优雅停机阶段，已停止Redis路由清理操作");
    }
}
