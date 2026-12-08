package org.flowengine.monitor.api.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.application.monitor.service.IMonitorConnectionPoolAppService;
import org.flowengine.common.core.domain.R;
import org.flowengine.monitor.domain.model.vo.ConnectionPoolStatsVO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 连接池监控 Controller。
 *
 * <p>2026-12-08 由 flowengine-application-monitor 的 org.flowengine.application.monitor.web 迁入 api 层，
 * 补齐 monitor 四件套。URL 与方法签名保持不变。
 */
@Validated
@Tag(name = "连接池监控", description = "数据库连接池监控接口")
@RestController
@RequestMapping("/monitor/connection-pool")
@RequiredArgsConstructor
public class MonitorConnectionPoolController {

    private final IMonitorConnectionPoolAppService connectionPoolService;

    @SaCheckPermission("monitor:connection-pool:list")
    @Operation(summary = "获取连接池统计", description = "获取所有连接池的统计信息")
    @GetMapping("/stats")
    public R<List<ConnectionPoolStatsVO>> getStats() {
        return R.ok(connectionPoolService.getStats());
    }

    @SaCheckPermission("monitor:connection-pool:query")
    @Operation(summary = "获取指定连接池统计", description = "根据名称获取指定连接池的统计信息")
    @GetMapping("/stats/{poolName}")
    public R<ConnectionPoolStatsVO> getStatsByName(@PathVariable("poolName") String poolName) {
        return R.ok(connectionPoolService.getStatsByName(poolName));
    }

    @SaCheckPermission("monitor:connection-pool:cleanup")
    @Operation(summary = "清理连接池", description = "清理所有连接池中的空闲连接")
    @PostMapping("/cleanup")
    public String cleanup() {
        return connectionPoolService.cleanup();
    }

    @SaCheckPermission("monitor:connection-pool:cleanup")
    @Operation(summary = "清理指定连接池", description = "根据名称清理指定连接池中的空闲连接")
    @PostMapping("/cleanup/{poolName}")
    public String cleanupByName(@PathVariable("poolName") String poolName) {
        return connectionPoolService.cleanupByName(poolName);
    }
}
