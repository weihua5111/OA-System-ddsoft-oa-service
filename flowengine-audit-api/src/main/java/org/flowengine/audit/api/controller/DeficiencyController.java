package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.ActionVerifyCmd;
import org.flowengine.audit.application.dto.DeficiencyActionCmd;
import org.flowengine.audit.application.dto.DeficiencyCertifyCmd;
import org.flowengine.audit.application.dto.DeficiencyCmd;
import org.flowengine.audit.application.dto.DeficiencyDetail;
import org.flowengine.audit.application.dto.DeficiencyGradeCmd;
import org.flowengine.audit.application.service.DeficiencyAppService;
import org.flowengine.audit.domain.model.entity.Deficiency;
import org.flowengine.audit.domain.model.entity.DeficiencyAction;
import org.flowengine.audit.domain.model.query.DeficiencyQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.stat.DeficiencyCandidate;
import org.flowengine.audit.domain.rule.DeficiencyGradeResult;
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
 * 缺陷认定接口：台账/详情/定级/认定审批/整改措施/验证/关闭/超期升级/测试与 CSA 候选转化。
 */
@RestController
@RequestMapping("/audit/v1/deficiency")
@RequiredArgsConstructor
public class DeficiencyController {

    private final DeficiencyAppService deficiencyAppService;

    @SaCheckPermission("audit:deficiency:query")
    @GetMapping("/page")
    public R<PageData<Deficiency>> page(DeficiencyQuery query) {
        return R.ok(deficiencyAppService.page(query));
    }

    @SaCheckPermission("audit:deficiency:query")
    @GetMapping("/candidates")
    public R<List<DeficiencyCandidate>> candidates() {
        return R.ok(deficiencyAppService.candidates());
    }

    @SaCheckPermission("audit:deficiency:query")
    @GetMapping("/{id}")
    public R<DeficiencyDetail> detail(@PathVariable String id) {
        return R.ok(deficiencyAppService.detail(id));
    }

    @SaCheckPermission("audit:deficiency:query")
    @PostMapping("/grade")
    public R<DeficiencyGradeResult> grade(@RequestBody DeficiencyGradeCmd cmd) {
        return R.ok(deficiencyAppService.grade(cmd));
    }

    @SaCheckPermission("audit:deficiency:add")
    @PostMapping("/create")
    public R<Deficiency> create(@RequestBody DeficiencyCmd cmd) {
        return R.ok(deficiencyAppService.create(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:deficiency:edit")
    @PostMapping("/{id}/update")
    public R<Void> update(@PathVariable String id, @RequestBody DeficiencyCmd cmd) {
        deficiencyAppService.update(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:deficiency:certify")
    @PostMapping("/{id}/certify")
    public R<Deficiency> certify(@PathVariable String id, @RequestBody DeficiencyCertifyCmd cmd) {
        return R.ok(deficiencyAppService.certify(id, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:deficiency:edit")
    @PostMapping("/action/save")
    public R<DeficiencyAction> saveAction(@RequestBody DeficiencyActionCmd cmd) {
        return R.ok(deficiencyAppService.saveAction(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:deficiency:edit")
    @PostMapping("/action/{actionId}/verify")
    public R<DeficiencyAction> verifyAction(@PathVariable String actionId, @RequestBody ActionVerifyCmd cmd) {
        return R.ok(deficiencyAppService.verifyAction(actionId, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:deficiency:close")
    @PostMapping("/{id}/close")
    public R<Deficiency> close(@PathVariable String id) {
        return R.ok(deficiencyAppService.close(id, AuditOperator.name()));
    }

    @SaCheckPermission("audit:deficiency:edit")
    @PostMapping("/escalate")
    public R<List<Deficiency>> escalate() {
        return R.ok(deficiencyAppService.escalate(AuditOperator.name()));
    }

    @SaCheckPermission("audit:deficiency:add")
    @PostMapping("/from-test/{testId}")
    public R<Deficiency> fromTest(@PathVariable String testId) {
        return R.ok(deficiencyAppService.fromTest(testId, AuditOperator.name()));
    }

    @SaCheckPermission("audit:deficiency:add")
    @PostMapping("/from-csa/{csaItemId}")
    public R<Deficiency> fromCsa(@PathVariable String csaItemId) {
        return R.ok(deficiencyAppService.fromCsa(csaItemId, AuditOperator.name()));
    }

    @SaCheckPermission("audit:deficiency:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        deficiencyAppService.delete(id, AuditOperator.name());
        return R.ok();
    }
}
