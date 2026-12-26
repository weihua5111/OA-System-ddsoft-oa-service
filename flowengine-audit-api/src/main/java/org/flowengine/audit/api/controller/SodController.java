package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.ConflictDetail;
import org.flowengine.audit.application.dto.ConflictHandleCmd;
import org.flowengine.audit.application.dto.ConflictWaiveCmd;
import org.flowengine.audit.application.dto.ScanResult;
import org.flowengine.audit.application.dto.SodRuleCmd;
import org.flowengine.audit.application.dto.SodRuleDetail;
import org.flowengine.audit.application.service.SodAppService;
import org.flowengine.audit.domain.model.entity.SodConflict;
import org.flowengine.audit.domain.model.entity.SodRule;
import org.flowengine.audit.domain.model.entity.SodScanLog;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.SodConflictQuery;
import org.flowengine.audit.domain.model.query.SodRuleQuery;
import org.flowengine.audit.domain.model.query.SodScanLogQuery;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 职责分离（SoD）接口：规则维护、扫描、扫描日志、冲突复核/豁免、整改清单导出。
 */
@RestController
@RequestMapping("/audit/v1/sod")
@RequiredArgsConstructor
public class SodController {

    private final SodAppService sodAppService;

    @SaCheckPermission("audit:sod:query")
    @GetMapping("/rule/page")
    public R<PageData<SodRule>> rulePage(SodRuleQuery query) {
        return R.ok(sodAppService.rulePage(query));
    }

    @SaCheckPermission("audit:sod:query")
    @GetMapping("/rule/{id}")
    public R<SodRuleDetail> ruleDetail(@PathVariable String id) {
        return R.ok(sodAppService.ruleDetail(id));
    }

    @SaCheckPermission("audit:sod:add")
    @PostMapping("/rule/create")
    public R<SodRule> createRule(@RequestBody SodRuleCmd cmd) {
        return R.ok(sodAppService.createRule(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:sod:edit")
    @PostMapping("/rule/{id}/update")
    public R<Void> updateRule(@PathVariable String id, @RequestBody SodRuleCmd cmd) {
        sodAppService.updateRule(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:sod:remove")
    @DeleteMapping("/rule/{id}")
    public R<Void> deleteRule(@PathVariable String id) {
        sodAppService.deleteRule(id, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:sod:scan")
    @PostMapping("/scan")
    public R<ScanResult> scan() {
        return R.ok(sodAppService.scan(AuditOperator.name()));
    }

    @SaCheckPermission("audit:sod:query")
    @GetMapping("/scan/log")
    public R<PageData<SodScanLog>> scanLog(SodScanLogQuery query) {
        return R.ok(sodAppService.scanLogPage(query));
    }

    @SaCheckPermission("audit:sod:query")
    @GetMapping("/conflict/page")
    public R<PageData<SodConflict>> conflictPage(SodConflictQuery query) {
        return R.ok(sodAppService.conflictPage(query));
    }

    @SaCheckPermission("audit:sod:query")
    @GetMapping("/conflict/export")
    public R<List<SodConflict>> exportConflicts(SodConflictQuery query) {
        return R.ok(sodAppService.exportConflicts(query));
    }

    @SaCheckPermission("audit:sod:query")
    @GetMapping("/conflict/{id}")
    public R<ConflictDetail> conflictDetail(@PathVariable String id) {
        return R.ok(sodAppService.conflictDetail(id));
    }

    @SaCheckPermission("audit:sod:edit")
    @PostMapping("/conflict/{id}/handle")
    public R<Void> handle(@PathVariable String id, @RequestBody ConflictHandleCmd cmd) {
        sodAppService.handleConflict(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:sod:edit")
    @PostMapping("/conflict/{id}/waive")
    public R<Void> waive(@PathVariable String id, @RequestBody ConflictWaiveCmd cmd) {
        sodAppService.waiveConflict(id, cmd, AuditOperator.name());
        return R.ok();
    }
}
