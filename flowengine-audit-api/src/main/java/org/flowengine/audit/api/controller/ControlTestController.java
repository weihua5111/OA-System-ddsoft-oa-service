package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.ControlTestCmd;
import org.flowengine.audit.application.dto.ControlTestDetail;
import org.flowengine.audit.application.dto.SampleExtractCmd;
import org.flowengine.audit.application.dto.SampleItem;
import org.flowengine.audit.application.dto.TestExecuteCmd;
import org.flowengine.audit.application.service.ControlTestAppService;
import org.flowengine.audit.domain.model.entity.ControlTest;
import org.flowengine.audit.domain.model.entity.TestSample;
import org.flowengine.audit.domain.model.query.ControlTestQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 控制测试接口。
 */
@RestController
@RequestMapping("/audit/v1/test")
@RequiredArgsConstructor
public class ControlTestController {

    private final ControlTestAppService testAppService;

    // ==================== 计划 ====================

    @SaCheckPermission("audit:test:query")
    @GetMapping("/plan/page")
    public R<PageData<ControlTest>> planPage(ControlTestQuery query) {
        return R.ok(testAppService.pagePlan(query));
    }

    @SaCheckPermission("audit:test:query")
    @GetMapping("/plan/{id}")
    public R<ControlTestDetail> planDetail(@PathVariable String id) {
        return R.ok(testAppService.planDetail(id));
    }

    @SaCheckPermission("audit:test:add")
    @PostMapping("/plan/create")
    public R<ControlTest> createPlan(@RequestBody ControlTestCmd cmd) {
        return R.ok(testAppService.createPlan(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:test:edit")
    @PostMapping("/plan/{id}/update")
    public R<Void> updatePlan(@PathVariable String id, @RequestBody ControlTestCmd cmd) {
        testAppService.updatePlan(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:test:remove")
    @DeleteMapping("/plan/{id}")
    public R<Void> deletePlan(@PathVariable String id) {
        testAppService.deletePlan(id, AuditOperator.name());
        return R.ok();
    }

    // ==================== 执行 / 复核 ====================

    @SaCheckPermission("audit:test:execute")
    @PostMapping("/{id}/execute")
    public R<ControlTest> execute(@PathVariable String id, @RequestBody TestExecuteCmd cmd) {
        return R.ok(testAppService.execute(id, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:test:review")
    @PostMapping("/{id}/review")
    public R<ControlTest> review(@PathVariable String id, @RequestBody Map<String, Object> body) {
        boolean approved = Boolean.TRUE.equals(body.get("approved"));
        String comment = body.get("comment") == null ? null : String.valueOf(body.get("comment"));
        return R.ok(testAppService.review(id, approved, comment, AuditOperator.name()));
    }

    // ==================== 样本 ====================

    @SaCheckPermission("audit:test:query")
    @GetMapping("/{id}/sample/list")
    public R<List<TestSample>> sampleList(@PathVariable String id) {
        return R.ok(testAppService.sampleList(id));
    }

    @SaCheckPermission("audit:test:edit")
    @PostMapping("/{id}/sample/save")
    public R<TestSample> saveSample(@PathVariable String id, @RequestBody SampleItem item) {
        return R.ok(testAppService.saveSample(id, item, AuditOperator.name()));
    }

    @SaCheckPermission("audit:test:remove")
    @DeleteMapping("/sample/{sampleId}")
    public R<Void> deleteSample(@PathVariable String sampleId) {
        testAppService.deleteSample(sampleId, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:test:query")
    @PostMapping("/sample/extract")
    public R<Map<String, Object>> extract(@RequestBody SampleExtractCmd cmd) {
        return R.ok(testAppService.extractSample(cmd));
    }

    // ==================== 回写 / 候选 ====================

    @SaCheckPermission("audit:test:execute")
    @PostMapping("/{id}/result/feedback")
    public R<Void> feedback(@PathVariable String id) {
        testAppService.feedback(id, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:test:query")
    @GetMapping("/deficiency-candidates")
    public R<List<ControlTest>> deficiencyCandidates() {
        return R.ok(testAppService.deficiencyCandidates());
    }
}
