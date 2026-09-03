package org.flowengine.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Graceful shutdown listener
 *
 * <p>Records logs when application is closed to help troubleshoot issues.
 * Uses highest precedence to ensure logs are recorded first when application closes.
 *
 * <p>Graceful shutdown flow:
 * <ol>
 *   <li>Receive shutdown signal (SIGTERM)</li>
 *   <li>Stop accepting new requests</li>
 *   <li>Wait for in-flight requests to complete (timeout configured by spring.lifecycle.timeout-per-shutdown-phase)</li>
 *   <li>Close Spring context</li>
 *   <li>Release resources (database connections, thread pools, etc.)</li>
 * </ol>
 *
 * @author 陈伟华 Team
 * @see <a href="https://docs.spring.io/spring-boot/docs/current/reference/htmlsingle/#web.undertow.shutdown">Undertow Graceful Shutdown</a>
 * @see <a href="https://docs.spring.io/spring-boot/docs/current/reference/htmlsingle/#context-closing">Spring Boot Graceful Shutdown</a>
 */
@Slf4j
@Component
public class GracefulShutdownListener {

    /**
     * Graceful shutdown timeout in seconds
     * Must match spring.lifecycle.timeout-per-shutdown-phase configured in application-prod.yml
     */
    private static final int SHUTDOWN_TIMEOUT_SECONDS = 60;

    /**
     * Listens for application close events
     *
     * @param event Spring context closed event
     */
    @EventListener(ContextClosedEvent.class)
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public void onContextClosed(ContextClosedEvent event) {
        log.info("===========================================");
        log.info("[GRACEFUL_SHUTDOWN] Received shutdown signal, stopping service...");
        log.info("[GRACEFUL_SHUTDOWN] Waiting for in-flight requests to complete");
        log.info("[GRACEFUL_SHUTDOWN] Timeout: {} seconds", SHUTDOWN_TIMEOUT_SECONDS);
        log.info("===========================================");
    }
}
