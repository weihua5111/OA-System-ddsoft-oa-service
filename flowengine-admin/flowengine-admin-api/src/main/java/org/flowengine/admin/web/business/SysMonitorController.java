package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.SysMonitorService;
import org.flowengine.admin.domain.model.business.entity.SysMonitorAlert;
import org.flowengine.admin.domain.model.business.entity.SysMonitorConfig;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Monitor资源泄漏检测控制器
 * 迁移自: jeespring monitor/MonitorController + ResourceLeakDetectorController
 */
@Slf4j
@RestController("feSysMonitorController")
@RequestMapping("/fe/business/monitor")
@RequiredArgsConstructor
public class SysMonitorController {

    private final SysMonitorService monitorService;

    @SaCheckPermission("system:monitor:query")
    @GetMapping("/config")
    public R<SysMonitorConfig> getConfig() {
        return R.ok(monitorService.getConfig());
    }

    @SaCheckPermission("system:monitor:edit")
    @PostMapping("/config")
    public R<Void> saveConfig(@RequestBody SysMonitorConfig config) {
        monitorService.saveConfig(config);
        return R.ok();
    }

    @SaCheckPermission("system:monitor:query")
    @GetMapping("/systemInfo")
    public R<Map<String, Object>> getSystemInfo() {
        return R.ok(monitorService.getSystemInfo());
    }

    @SaCheckPermission("system:monitor:query")
    @GetMapping("/stats")
    public R<Map<String, Object>> getStats() {
        return R.ok(monitorService.getResourceStats());
    }

    @SaCheckPermission("system:monitor:query")
    @GetMapping("/alerts")
    public R<List<SysMonitorAlert>> getAlerts() {
        return R.ok(monitorService.getAlerts());
    }

    @SaCheckPermission("system:monitor:query")
    @GetMapping("/alerts/unresolved")
    public R<List<SysMonitorAlert>> getUnresolvedAlerts() {
        return R.ok(monitorService.getUnresolvedAlerts());
    }

    @SaCheckPermission("system:monitor:edit")
    @PutMapping("/alerts/resolve/{id}")
    public R<Void> resolveAlert(@PathVariable Long id) {
        monitorService.resolveAlert(id);
        return R.ok();
    }

    @SaCheckPermission("system:monitor:edit")
    @DeleteMapping("/alerts")
    public R<Void> clearAllAlerts() {
        monitorService.clearAllAlerts();
        return R.ok();
    }

    @SaCheckPermission("system:monitor:edit")
    @PostMapping("/cleanup")
    public R<Void> triggerCleanup() {
        monitorService.triggerCleanup();
        return R.ok();
    }
}
