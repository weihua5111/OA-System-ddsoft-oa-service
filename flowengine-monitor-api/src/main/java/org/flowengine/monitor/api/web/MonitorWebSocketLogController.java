package org.flowengine.monitor.api.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.monitor.domain.model.aggregate.MonitorWebSocketLog;
import org.flowengine.monitor.domain.service.IMonitorWebSocketLogDomainService;
import org.flowengine.monitor.domain.vo.WebSocketLogStatsVO;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.List;

/**
 * WebSocket 日志监控 Controller。
 *
 * <p>2026-12-08 由 flowengine-monitor-infrastructure 的 org.flowengine.monitor.controller 迁入 api 层
 * （原先 Controller 错放在基础设施层），补齐 monitor 四件套。URL 与方法签名保持不变。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/monitor/websocket/log")
public class MonitorWebSocketLogController {

    private final IMonitorWebSocketLogDomainService webSocketLogDomainService;

    /**
     * 获取WebSocket日志统计
     */
    @SaCheckPermission("monitor:websocket:list")
    @GetMapping("/stats")
    public R<WebSocketLogStatsVO> getStats() {
        return R.ok(webSocketLogDomainService.getStats());
    }

    /**
     * 分页查询WebSocket日志
     */
    @SaCheckPermission("monitor:websocket:list")
    @GetMapping("/list")
    public TableDataInfo<MonitorWebSocketLog> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String userName,
            @RequestParam(required = false) String ipAddress) {
        List<MonitorWebSocketLog> list = webSocketLogDomainService.queryLogs(pageNum, pageSize, userName, ipAddress);
        long total = webSocketLogDomainService.countLogs(userName, ipAddress, null, null);
        return new TableDataInfo<>(list, total);
    }

    /**
     * 根据用户ID查询连接历史
     */
    @SaCheckPermission("monitor:websocket:list")
    @GetMapping("/history/{userId}")
    public R<List<MonitorWebSocketLog>> getHistory(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "50") Integer limit) {
        return R.ok(webSocketLogDomainService.getUserConnectionHistory(userId, limit));
    }

    /**
     * 统计指定时间范围内的连接数
     */
    @SaCheckPermission("monitor:websocket:list")
    @GetMapping("/count")
    public R<Long> count(
            @RequestParam(required = false) String userName,
            @RequestParam(required = false) String ipAddress,
            @RequestParam(required = false) Long minuteStart,
            @RequestParam(required = false) Long minuteEnd) {
        Date startDate = minuteStart != null ? new Date(minuteStart) : null;
        Date endDate = minuteEnd != null ? new Date(minuteEnd) : null;
        return R.ok(webSocketLogDomainService.countLogs(userName, ipAddress, startDate, endDate));
    }
}
