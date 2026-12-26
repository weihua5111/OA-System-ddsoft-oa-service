package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.StdRiskMapCmd;
import org.flowengine.audit.application.dto.StdRiskMapNode;
import org.flowengine.audit.application.dto.StdRiskSyncResult;
import org.flowengine.audit.application.service.StdRiskMapAppService;
import org.flowengine.audit.domain.model.query.StdRiskMapQuery;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 四级风险地图接口。
 */
@RestController
@RequestMapping("/audit/v1/std/risk-map")
@RequiredArgsConstructor
public class StdRiskMapController {

    private final StdRiskMapAppService riskMapAppService;

    @SaCheckPermission("audit:std:query")
    @GetMapping("/tree")
    public R<java.util.List<StdRiskMapNode>> tree(StdRiskMapQuery query) {
        return R.ok(riskMapAppService.tree(query));
    }

    @SaCheckPermission("audit:std:query")
    @GetMapping("/node/{id}")
    public R<StdRiskMapNode> node(@PathVariable String id) {
        return R.ok(riskMapAppService.node(id));
    }

    @SaCheckPermission("audit:std:add")
    @PostMapping("/create")
    public R<String> create(@RequestBody StdRiskMapCmd cmd) {
        return R.ok("操作成功", riskMapAppService.create(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:std:edit")
    @PostMapping("/{id}/update")
    public R<Void> update(@PathVariable String id, @RequestBody StdRiskMapCmd cmd) {
        riskMapAppService.update(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:std:edit")
    @PostMapping("/{id}/move")
    public R<Void> move(@PathVariable String id, @RequestBody Map<String, String> body) {
        riskMapAppService.move(id, body.get("parentId"), AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:std:edit")
    @PostMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable String id, @RequestBody Map<String, String> body) {
        riskMapAppService.changeStatus(id, body.get("status"), AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:std:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        riskMapAppService.delete(id, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:std:edit")
    @PostMapping("/{id}/sync-to-risk")
    public R<StdRiskSyncResult> syncToRisk(@PathVariable String id) {
        return R.ok(riskMapAppService.syncToRisk(id, AuditOperator.name()));
    }

    @SaCheckPermission("audit:std:edit")
    @PostMapping("/batch-sync")
    public R<Map<String, Object>> batchSync() {
        return R.ok(riskMapAppService.batchSync(AuditOperator.name()));
    }
}
