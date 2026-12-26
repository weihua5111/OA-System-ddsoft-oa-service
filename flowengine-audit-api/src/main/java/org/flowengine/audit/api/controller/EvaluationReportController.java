package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.EvaluationCmd;
import org.flowengine.audit.application.dto.EvaluationDetail;
import org.flowengine.audit.application.dto.EvaluationSectionCmd;
import org.flowengine.audit.application.dto.ReviewCmd;
import org.flowengine.audit.application.service.EvaluationReportAppService;
import org.flowengine.audit.domain.model.entity.EvaluationReport;
import org.flowengine.audit.domain.model.entity.EvaluationSection;
import org.flowengine.audit.domain.model.query.EvaluationQuery;
import org.flowengine.audit.domain.model.query.PageData;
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
 * 内控评价报告接口：汇总生成/章节编辑/三级复核/签发/更正版本/对账。
 */
@RestController
@RequestMapping("/audit/v1/evaluation")
@RequiredArgsConstructor
public class EvaluationReportController {

    private final EvaluationReportAppService evaluationReportAppService;

    @SaCheckPermission("audit:evaluation:query")
    @GetMapping("/page")
    public R<PageData<EvaluationReport>> page(EvaluationQuery query) {
        return R.ok(evaluationReportAppService.page(query));
    }

    @SaCheckPermission("audit:evaluation:query")
    @GetMapping("/{id}")
    public R<EvaluationDetail> detail(@PathVariable String id) {
        return R.ok(evaluationReportAppService.detail(id));
    }

    @SaCheckPermission("audit:evaluation:query")
    @GetMapping("/{id}/reconcile")
    public R<Map<String, Object>> reconcile(@PathVariable String id) {
        return R.ok(evaluationReportAppService.summaryReconcile(id));
    }

    @SaCheckPermission("audit:evaluation:add")
    @PostMapping("/create")
    public R<EvaluationReport> create(@RequestBody EvaluationCmd cmd) {
        return R.ok(evaluationReportAppService.create(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:evaluation:edit")
    @PostMapping("/{id}/generate")
    public R<EvaluationReport> generate(@PathVariable String id) {
        return R.ok(evaluationReportAppService.generate(id, AuditOperator.name()));
    }

    @SaCheckPermission("audit:evaluation:edit")
    @PostMapping("/section/save")
    public R<EvaluationSection> saveSection(@RequestBody EvaluationSectionCmd cmd) {
        return R.ok(evaluationReportAppService.saveSection(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:evaluation:review")
    @PostMapping("/{id}/review")
    public R<EvaluationReport> review(@PathVariable String id, @RequestBody ReviewCmd cmd) {
        return R.ok(evaluationReportAppService.review(id, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:evaluation:sign")
    @PostMapping("/{id}/issue")
    public R<EvaluationReport> issue(@PathVariable String id) {
        return R.ok(evaluationReportAppService.issue(id, AuditOperator.name()));
    }

    @SaCheckPermission("audit:evaluation:sign")
    @PostMapping("/{id}/revise")
    public R<EvaluationReport> revise(@PathVariable String id) {
        return R.ok(evaluationReportAppService.revise(id, AuditOperator.name()));
    }

    @SaCheckPermission("audit:evaluation:edit")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        evaluationReportAppService.delete(id, AuditOperator.name());
        return R.ok();
    }
}
