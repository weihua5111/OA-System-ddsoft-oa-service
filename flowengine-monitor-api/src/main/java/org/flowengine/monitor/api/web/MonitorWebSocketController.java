package org.flowengine.monitor.api.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.application.monitor.service.IMonitorWebSocketAppService;
import org.flowengine.common.core.domain.R;
import org.flowengine.monitor.domain.model.vo.WebSocketStatsVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * WebSocket 监控 Controller。
 *
 * <p>2026-12-08 由 flowengine-application-monitor 的 org.flowengine.application.monitor.web 迁入 api 层，
 * 补齐 monitor 四件套。URL 与方法签名保持不变。
 */
@Validated
@Tag(name = "WebSocket监控", description = "WebSocket连接监控接口")
@RestController
@RequestMapping("/monitor/websocket")
@RequiredArgsConstructor
public class MonitorWebSocketController {

    private final IMonitorWebSocketAppService webSocketService;

    @SaCheckPermission("monitor:websocket:list")
    @Operation(summary = "获取WebSocket统计", description = "获取当前WebSocket连接统计信息")
    @GetMapping("/stats")
    public R<WebSocketStatsVO> getStats() {
        return R.ok(webSocketService.getStats());
    }

    @SaCheckPermission("monitor:websocket:cleanup")
    @Operation(summary = "清理WebSocket连接", description = "清理所有WebSocket连接")
    @PostMapping("/cleanup")
    public String cleanup() {
        return webSocketService.cleanup();
    }

    @SaCheckPermission("monitor:websocket:cleanup")
    @Operation(summary = "清理用户WebSocket连接", description = "清理指定用户的WebSocket连接")
    @PostMapping("/cleanup/user/{userId}")
    public String cleanupByUser(@PathVariable("userId") Long userId) {
        return webSocketService.cleanupByUserId(userId);
    }

    @SaCheckPermission("monitor:websocket:cleanup")
    @Operation(summary = "清理空闲连接", description = "清理空闲时间超过指定时间的WebSocket连接")
    @PostMapping("/cleanup/idle")
    public R<Integer> cleanupIdleConnections(
            @Parameter(description = "空闲超时时间（秒）") @RequestParam(defaultValue = "300") long idleTimeoutSeconds) {
        return R.ok(webSocketService.cleanupIdleConnections(idleTimeoutSeconds));
    }
}
