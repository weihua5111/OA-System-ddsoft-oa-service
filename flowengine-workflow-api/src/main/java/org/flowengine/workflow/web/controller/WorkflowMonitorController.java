package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.WorkflowMonitorService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 诊断监控控制器
 * 提供CPU监控、堆内存监控、资源泄漏检测、资源管理等监控接口
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/monitor")
@Tag(name = "诊断监控", description = "系统诊断监控接口 - CPU/内存/资源泄漏/资源管理")
@SaCheckLogin
public class WorkflowMonitorController {

    private final WorkflowMonitorService monitorService;

    // ==================== 8.3 CPU监控 ====================

    /**
     * 获取CPU状态
     */
    @GetMapping("/cpu/status")
    @Operation(summary = "CPU状态", description = "获取CPU使用状态信息")
    public R<Map<String, Object>> getCpuStatus() {
        log.debug("获取CPU状态");
        return R.ok(monitorService.getCpuStatus());
    }

    /**
     * 获取CPU报表
     */
    @GetMapping("/cpu/report")
    @Operation(summary = "CPU报表", description = "获取CPU使用报表数据")
    public R<Map<String, Object>> getCpuReport() {
        log.debug("获取CPU报表");
        return R.ok(monitorService.getCpuReport());
    }

    /**
     * 获取系统信息
     */
    @GetMapping("/cpu/system")
    @Operation(summary = "系统信息", description = "获取操作系统详细信息")
    public R<Map<String, Object>> getSystemInfo() {
        log.debug("获取系统信息");
        return R.ok(monitorService.getSystemInfo());
    }

    /**
     * 获取日志信息
     */
    @GetMapping("/cpu/logging")
    @Operation(summary = "日志信息", description = "获取CPU相关日志信息")
    public R<Map<String, Object>> getLoggingInfo() {
        log.debug("获取CPU日志信息");
        return R.ok(monitorService.getLoggingInfo());
    }

    /**
     * 获取健康状态
     */
    @GetMapping("/cpu/health")
    @Operation(summary = "健康状态", description = "获取系统健康状态")
    public R<Map<String, Object>> getHealthStatus() {
        log.debug("获取健康状态");
        return R.ok(monitorService.getHealthStatus());
    }

    /**
     * 获取配置信息
     */
    @GetMapping("/cpu/config")
    @Operation(summary = "配置信息", description = "获取监控配置信息")
    public R<Map<String, Object>> getConfig() {
        log.debug("获取监控配置");
        return R.ok(monitorService.getConfig());
    }

    // ==================== 8.4 堆内存监控 ====================

    /**
     * 获取堆内存状态
     */
    @GetMapping("/heap/status")
    @Operation(summary = "堆内存状态", description = "获取JVM堆内存使用状态")
    public R<Map<String, Object>> getHeapStatus() {
        log.debug("获取堆内存状态");
        return R.ok(monitorService.getHeapStatus());
    }

    /**
     * 获取堆内存报表
     */
    @GetMapping("/heap/report")
    @Operation(summary = "堆内存报表", description = "获取堆内存使用报表")
    public R<Map<String, Object>> getHeapReport() {
        log.debug("获取堆内存报表");
        return R.ok(monitorService.getHeapReport());
    }

    /**
     * 获取堆内存历史
     */
    @GetMapping("/heap/history")
    @Operation(summary = "堆内存历史", description = "获取堆内存历史数据")
    public R<Map<String, Object>> getHeapHistory() {
        log.debug("获取堆内存历史");
        return R.ok(monitorService.getHeapHistory());
    }

    // ==================== 8.5 资源泄漏检测 ====================

    /**
     * 获取资源泄漏状态
     */
    @GetMapping("/resource-leak/status")
    @Operation(summary = "资源泄漏状态", description = "检测资源泄漏状态")
    public R<Map<String, Object>> getResourceLeakStatus() {
        log.debug("获取资源泄漏状态");
        return R.ok(monitorService.getResourceLeakStatus());
    }

    /**
     * 获取资源泄漏报表
     */
    @GetMapping("/resource-leak/report")
    @Operation(summary = "资源泄漏报表", description = "获取资源泄漏分析报表")
    public R<Map<String, Object>> getResourceLeakReport() {
        log.debug("获取资源泄漏报表");
        return R.ok(monitorService.getResourceLeakReport());
    }

    /**
     * 获取资源泄漏历史
     */
    @GetMapping("/resource-leak/history")
    @Operation(summary = "资源泄漏历史", description = "获取资源泄漏历史记录")
    public R<Map<String, Object>> getResourceLeakHistory() {
        log.debug("获取资源泄漏历史");
        return R.ok(monitorService.getResourceLeakHistory());
    }

    // ==================== 8.6 资源管理 ====================

    /**
     * 获取资源状态
     */
    @GetMapping("/resource/status")
    @Operation(summary = "资源状态", description = "获取系统资源使用状态")
    public R<Map<String, Object>> getResourceStatus() {
        log.debug("获取资源状态");
        return R.ok(monitorService.getResourceStatus());
    }

    /**
     * 获取资源报表
     */
    @GetMapping("/resource/report")
    @Operation(summary = "资源报表", description = "获取资源使用报表")
    public R<Map<String, Object>> getResourceReport() {
        log.debug("获取资源报表");
        return R.ok(monitorService.getResourceReport());
    }

    /**
     * 获取资源历史
     */
    @GetMapping("/resource/history")
    @Operation(summary = "资源历史", description = "获取资源使用历史")
    public R<Map<String, Object>> getResourceHistory() {
        log.debug("获取资源历史");
        return R.ok(monitorService.getResourceHistory());
    }

    /**
     * 获取热点资源
     */
    @GetMapping("/resource/hot")
    @Operation(summary = "热点资源", description = "获取高内存占用的热点资源")
    public R<Map<String, Object>> getHotResources() {
        log.debug("获取热点资源");
        return R.ok(monitorService.getHotResources());
    }
}
