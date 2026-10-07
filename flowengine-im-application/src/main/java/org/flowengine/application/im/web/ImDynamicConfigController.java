package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImDynamicConfigMonitor;
import org.flowengine.infrastructure.im.config.ImDynamicConfigService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 20260908-新增：IM动态配置管理控制器
 * <p>
 * 20260912：补鉴权——原无登录校验，可改集群规模；需 {@code monitor:im:config} 或 {@code monitor:websocket:edit}。
 * <p>
 * 功能说明：
 * 1. 查看当前动态配置状态
 * 2. 手动调整配置规模
 * 3. 查看配置变更历史
 * 4. 触发配置检查和调整
 * 5. 重置配置为默认值
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@RestController
@RequestMapping("/fe/im/dynamic-config")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.im", name = "dynamic-config-enabled", havingValue = "true")
@SaCheckPermission(value = {"monitor:im:config", "monitor:websocket:edit"}, mode = SaMode.OR)
public class ImDynamicConfigController {

    private final ImDynamicConfigService dynamicConfigService;
    private final ImDynamicConfigMonitor dynamicConfigMonitor;

    /**
     * 获取当前配置状态
     */
    @GetMapping("/status")
    public R<Map<String, Object>> getStatus() {
        return R.ok(Map.of(
                "dynamicConfig", dynamicConfigService.getStats(),
                "monitor", dynamicConfigMonitor.getStats(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * 获取当前配置详情
     */
    @GetMapping("/config")
    public R<Map<String, Object>> getCurrentConfig() {
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        return R.ok(Map.of(
                "config", config,
                "scale", dynamicConfigService.getCurrentScale().name(),
                "onlineUsers", dynamicConfigService.getCurrentOnlineUsers(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * 手动设置配置规模
     */
    @PostMapping("/scale")
    public R<Map<String, Object>> setScale(@RequestParam String scale, @RequestParam(required = false) String reason) {
        try {
            ImDynamicConfigService.UserScale targetScale = ImDynamicConfigService.UserScale.valueOf(scale.toUpperCase());
            String adjustReason = reason != null ? reason : "手动调整";

            dynamicConfigService.manualSetScale(targetScale, adjustReason);

            return R.ok(Map.of(
                    "success", true,
                    "message", "配置规模已手动调整",
                    "oldScale", dynamicConfigService.getCurrentScale().name(),
                    "newScale", scale.toUpperCase(),
                    "reason", adjustReason,
                    "timestamp", System.currentTimeMillis()
            ));
        } catch (IllegalArgumentException e) {
            return R.ok(Map.of(
                    "success", false,
                    "message", "无效的配置规模: " + scale,
                    "validScales", ImDynamicConfigService.UserScale.values(),
                    "timestamp", System.currentTimeMillis()
            ));
        }
    }

    /**
     * 手动触发配置检查和调整
     */
    @PostMapping("/check")
    public R<Map<String, Object>> manualCheck() {
        dynamicConfigMonitor.manualCheckAndAdjust();

        return R.ok(Map.of(
                "success", true,
                "message", "已手动触发配置检查",
                "currentScale", dynamicConfigService.getCurrentScale().name(),
                "onlineUsers", dynamicConfigService.getCurrentOnlineUsers(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * 获取配置变更历史
     */
    @GetMapping("/history")
    public R<Map<String, Object>> getChangeHistory() {
        return R.ok(Map.of(
                "changeCount", dynamicConfigService.getConfigChangeCount(),
                "history", dynamicConfigService.getChangeHistory(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * 获取所有配置阶梯对比表
     */
    @GetMapping("/tiers")
    public R<Map<String, Object>> getTierComparison() {
        return R.ok(Map.of(
                "tiers", dynamicConfigService.getTierComparison(),
                "currentScale", dynamicConfigService.getCurrentScale().name(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * 重置配置为默认值
     */
    @PostMapping("/reset")
    public R<Map<String, Object>> resetToDefault() {
        dynamicConfigService.resetToDefault();

        return R.ok(Map.of(
                "success", true,
                "message", "配置已重置为默认值",
                "currentScale", dynamicConfigService.getCurrentScale().name(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * 更新在线用户数（用于测试或手动触发）
     */
    @PostMapping("/online-users")
    public R<Map<String, Object>> updateOnlineUsers(@RequestParam int count, @RequestParam(required = false) String reason) {
        String adjustReason = reason != null ? reason : "手动更新在线用户数";
        boolean configChanged = dynamicConfigService.updateOnlineUsers(count, adjustReason);

        return R.ok(Map.of(
                "success", true,
                "message", "在线用户数已更新",
                "onlineUsers", count,
                "configChanged", configChanged,
                "currentScale", dynamicConfigService.getCurrentScale().name(),
                "reason", adjustReason,
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * 设置监控间隔
     */
    @PostMapping("/monitor-interval")
    public R<Map<String, Object>> setMonitorInterval(@RequestParam long seconds) {
        dynamicConfigMonitor.setMonitorIntervalSeconds(seconds);

        return R.ok(Map.of(
                "success", true,
                "message", "监控间隔已更新",
                "monitorIntervalSeconds", seconds,
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * 设置滞后因子
     */
    @PostMapping("/adjustment-lag")
    public R<Map<String, Object>> setAdjustmentLag(@RequestParam double lag) {
        try {
            dynamicConfigMonitor.setAdjustmentLag(lag);

            return R.ok(Map.of(
                    "success", true,
                    "message", "滞后因子已更新",
                    "adjustmentLag", lag,
                    "timestamp", System.currentTimeMillis()
            ));
        } catch (IllegalArgumentException e) {
            return R.ok(Map.of(
                    "success", false,
                    "message", e.getMessage(),
                    "timestamp", System.currentTimeMillis()
            ));
        }
    }
}
