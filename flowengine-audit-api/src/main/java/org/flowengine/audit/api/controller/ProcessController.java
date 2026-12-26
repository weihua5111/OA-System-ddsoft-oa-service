package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.NarrativeSaveCmd;
import org.flowengine.audit.application.dto.ProcessCmd;
import org.flowengine.audit.application.dto.ProcessDetail;
import org.flowengine.audit.application.dto.ProcessStatusCmd;
import org.flowengine.audit.application.dto.ChainView;
import org.flowengine.audit.application.service.ProcessAppService;
import org.flowengine.audit.domain.model.entity.OrgProcess;
import org.flowengine.audit.domain.model.entity.PolicyDoc;
import org.flowengine.audit.domain.model.entity.ProcessNarrative;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.ProcessQuery;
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
 * 流程库接口（分页/下拉/详情/新增/修订/状态/删除、叙述维护、流程→风险→控制联动、关联制度）。
 */
@RestController
@RequestMapping("/audit/v1/process")
@RequiredArgsConstructor
public class ProcessController {

    private final ProcessAppService processAppService;

    @SaCheckPermission("audit:process:query")
    @GetMapping("/page")
    public R<PageData<OrgProcess>> page(ProcessQuery query) {
        return R.ok(processAppService.page(query));
    }

    @SaCheckPermission("audit:process:query")
    @GetMapping("/options")
    public R<List<OrgProcess>> options() {
        return R.ok(processAppService.options());
    }

    @SaCheckPermission("audit:process:query")
    @GetMapping("/{id}")
    public R<ProcessDetail> detail(@PathVariable String id) {
        return R.ok(processAppService.detail(id));
    }

    @SaCheckPermission("audit:process:add")
    @PostMapping("/create")
    public R<OrgProcess> create(@RequestBody ProcessCmd cmd) {
        return R.ok(processAppService.create(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:process:edit")
    @PostMapping("/{id}/update")
    public R<Void> update(@PathVariable String id, @RequestBody ProcessCmd cmd) {
        processAppService.update(id, cmd, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:process:edit")
    @PostMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable String id, @RequestBody ProcessStatusCmd cmd) {
        processAppService.changeStatus(id, cmd.status(), cmd.reason(), AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:process:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        processAppService.delete(id, AuditOperator.name());
        return R.ok();
    }

    @SaCheckPermission("audit:process:query")
    @GetMapping("/{id}/narratives")
    public R<List<ProcessNarrative>> narratives(@PathVariable String id) {
        return R.ok(processAppService.detail(id).narratives());
    }

    @SaCheckPermission("audit:process:edit")
    @PostMapping("/{id}/narratives")
    public R<List<ProcessNarrative>> saveNarratives(@PathVariable String id, @RequestBody NarrativeSaveCmd cmd) {
        return R.ok(processAppService.saveNarratives(id, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:process:query")
    @GetMapping("/{id}/chain")
    public R<ChainView> chain(@PathVariable String id) {
        return R.ok(processAppService.chain(id));
    }

    @SaCheckPermission("audit:process:query")
    @GetMapping("/{id}/policy-list")
    public R<List<PolicyDoc>> policyList(@PathVariable String id) {
        return R.ok(processAppService.policyList(id));
    }
}
