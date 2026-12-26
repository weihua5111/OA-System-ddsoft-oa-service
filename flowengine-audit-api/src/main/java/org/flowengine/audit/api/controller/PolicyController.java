package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.PolicyCmd;
import org.flowengine.audit.application.dto.PolicyDetail;
import org.flowengine.audit.application.dto.PolicyStatusCmd;
import org.flowengine.audit.application.service.PolicyAppService;
import org.flowengine.audit.domain.model.entity.OrgProcess;
import org.flowengine.audit.domain.model.entity.PolicyDoc;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.PolicyQuery;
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
 * 制度库接口（分页/详情/新增/修订/状态/删除、到期提醒清单、关联流程）。
 */
@RestController
@RequestMapping("/audit/v1/policy")
@RequiredArgsConstructor
public class PolicyController {

    private final PolicyAppService policyAppService;

    @SaCheckPermission("audit:policy:query")
    @GetMapping("/page")
    public R<PageData<PolicyDoc>> page(PolicyQuery query) {
        return R.ok(policyAppService.page(query));
    }

    @SaCheckPermission("audit:policy:query")
    @GetMapping("/expiring")
    public R<List<PolicyDoc>> expiring(@RequestParam(defaultValue = "30") Integer days) {
        return R.ok(policyAppService.expiring(days));
    }

    @SaCheckPermission("audit:policy:query")
    @GetMapping("/{id}")
    public R<PolicyDetail> detail(@PathVariable String id) {
        return R.ok(policyAppService.detail(id));
    }

    @SaCheckPermission("audit:policy:add")
    @PostMapping("/create")
    public R<PolicyDoc> create(@RequestBody PolicyCmd cmd) {
        return R.ok(policyAppService.create(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:policy:edit")
    @PostMapping("/{id}/update")
    public R<Void> update(@PathVariable String id, @RequestBody PolicyCmd cmd) {
        policyAppService.update(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:policy:edit")
    @PostMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable String id, @RequestBody PolicyStatusCmd cmd) {
        policyAppService.changeStatus(id, cmd.status(), AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:policy:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        policyAppService.delete(id, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:policy:query")
    @GetMapping("/{id}/process-list")
    public R<List<OrgProcess>> processList(@PathVariable String id) {
        return R.ok(policyAppService.processList(id));
    }
}
