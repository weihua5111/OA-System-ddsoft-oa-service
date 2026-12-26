package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.RiskAssessCmd;
import org.flowengine.audit.application.dto.RiskCmd;
import org.flowengine.audit.application.dto.RiskDetail;
import org.flowengine.audit.application.dto.RiskStatusCmd;
import org.flowengine.audit.application.service.RiskAppService;
import org.flowengine.audit.domain.model.entity.Risk;
import org.flowengine.audit.domain.model.entity.RiskAssessment;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.RiskQuery;
import org.flowengine.audit.domain.model.stat.HeatmapCell;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 风险库接口（分页/详情/热力图/新增/修订/评估/状态流转/删除）。
 */
@RestController
@RequestMapping("/audit/v1/risk")
@RequiredArgsConstructor
public class RiskController {

    private final RiskAppService riskAppService;

    @SaCheckPermission("audit:risk:query")
    @GetMapping("/page")
    public R<PageData<Risk>> page(RiskQuery query) {
        return R.ok(riskAppService.page(query));
    }

    @SaCheckPermission("audit:risk:query")
    @GetMapping("/heatmap")
    public R<List<HeatmapCell>> heatmap() {
        return R.ok(riskAppService.heatmap());
    }

    @SaCheckPermission("audit:risk:query")
    @GetMapping("/assessment/recent")
    public R<List<RiskAssessment>> recentAssessments(@RequestParam(defaultValue = "8") int limit) {
        return R.ok(riskAppService.recentAssessments(limit));
    }

    @SaCheckPermission("audit:risk:query")
    @GetMapping("/{id}")
    public R<RiskDetail> detail(@PathVariable String id) {
        return R.ok(riskAppService.detail(id));
    }

    @SaCheckPermission("audit:risk:add")
    @PostMapping("/create")
    public R<Risk> create(@RequestBody RiskCmd cmd) {
        return R.ok(riskAppService.create(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:risk:edit")
    @PostMapping("/{id}/update")
    public R<Void> update(@PathVariable String id, @RequestBody RiskCmd cmd) {
        riskAppService.update(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:risk:assess")
    @PostMapping("/{id}/assess")
    public R<RiskAssessment> assess(@PathVariable String id, @RequestBody RiskAssessCmd cmd) {
        return R.ok(riskAppService.assess(id, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:risk:edit")
    @PostMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable String id, @RequestBody RiskStatusCmd cmd) {
        riskAppService.changeStatus(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:risk:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        riskAppService.delete(id, AuditOperator.name());
        return R.ok();
    }
}