package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.AccessCmd;
import org.flowengine.audit.application.dto.AccessCheckCmd;
import org.flowengine.audit.application.dto.FindingCmd;
import org.flowengine.audit.application.dto.FindingStatusCmd;
import org.flowengine.audit.application.dto.RequestCmd;
import org.flowengine.audit.application.service.ExternalAuditAppService;
import org.flowengine.audit.domain.model.entity.CertControl;
import org.flowengine.audit.domain.model.entity.Certification;
import org.flowengine.audit.domain.model.entity.ExternalAccess;
import org.flowengine.audit.domain.model.entity.ExternalFinding;
import org.flowengine.audit.domain.model.entity.ExternalRequest;
import org.flowengine.audit.domain.model.query.ExternalAccessQuery;
import org.flowengine.audit.domain.model.query.ExternalFindingQuery;
import org.flowengine.audit.domain.model.query.ExternalRequestQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 外部审计协同接口：授权（最小权限/有效期/回收/越权校验）、PBC 需求流转、外审发现跟踪、认证映射只读。
 */
@RestController
@RequestMapping("/audit/v1/external")
@RequiredArgsConstructor
public class ExternalAuditController {

    private final ExternalAuditAppService externalAuditAppService;

    // ============ 外审授权 ============

    @SaCheckPermission("audit:external:query")
    @GetMapping("/access/page")
    public R<PageData<ExternalAccess>> accessPage(ExternalAccessQuery query) {
        return R.ok(externalAuditAppService.accessPage(query));
    }

    @SaCheckPermission("audit:external:query")
    @GetMapping("/access/{id}")
    public R<ExternalAccess> accessDetail(@PathVariable String id) {
        return R.ok(externalAuditAppService.accessDetail(id));
    }

    @SaCheckPermission("audit:external:query")
    @PostMapping("/access/check")
    public R<Map<String, Object>> checkAccess(@RequestBody AccessCheckCmd cmd) {
        return R.ok(externalAuditAppService.checkAccess(cmd.accessId(), cmd.scope()));
    }

    @SaCheckPermission("audit:external:add")
    @PostMapping("/access/create")
    public R<ExternalAccess> createAccess(@RequestBody AccessCmd cmd) {
        return R.ok(externalAuditAppService.createAccess(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:external:edit")
    @PostMapping("/access/{id}/update")
    public R<ExternalAccess> updateAccess(@PathVariable String id, @RequestBody AccessCmd cmd) {
        return R.ok(externalAuditAppService.updateAccess(id, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:external:edit")
    @PostMapping("/access/{id}/revoke")
    public R<ExternalAccess> revokeAccess(@PathVariable String id) {
        return R.ok(externalAuditAppService.revokeAccess(id, AuditOperator.name()));
    }

    @SaCheckPermission("audit:external:edit")
    @PostMapping("/access/expire-scan")
    public R<Map<String, Object>> expireScan() {
        return R.ok(externalAuditAppService.expireScan(AuditOperator.name()));
    }

    // ============ PBC 需求 ============

    @SaCheckPermission("audit:external:query")
    @GetMapping("/request/page")
    public R<PageData<ExternalRequest>> requestPage(ExternalRequestQuery query) {
        return R.ok(externalAuditAppService.requestPage(query));
    }

    @SaCheckPermission("audit:external:add")
    @PostMapping("/request/create")
    public R<ExternalRequest> createRequest(@RequestBody RequestCmd cmd) {
        return R.ok(externalAuditAppService.createRequest(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:external:edit")
    @PostMapping("/request/{id}/upload")
    public R<ExternalRequest> uploadRequest(@PathVariable String id) {
        return R.ok(externalAuditAppService.uploadRequest(id, AuditOperator.name()));
    }

    @SaCheckPermission("audit:external:edit")
    @PostMapping("/request/{id}/receive")
    public R<ExternalRequest> receiveRequest(@PathVariable String id) {
        return R.ok(externalAuditAppService.receiveRequest(id, AuditOperator.name()));
    }

    @SaCheckPermission("audit:external:edit")
    @PostMapping("/request/{id}/confirm")
    public R<ExternalRequest> confirmRequest(@PathVariable String id) {
        return R.ok(externalAuditAppService.confirmRequest(id, AuditOperator.name()));
    }

    // ============ 外审发现 ============

    @SaCheckPermission("audit:external:query")
    @GetMapping("/finding/page")
    public R<PageData<ExternalFinding>> findingPage(ExternalFindingQuery query) {
        return R.ok(externalAuditAppService.findingPage(query));
    }

    @SaCheckPermission("audit:external:add")
    @PostMapping("/finding/create")
    public R<ExternalFinding> createFinding(@RequestBody FindingCmd cmd) {
        return R.ok(externalAuditAppService.createFinding(cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:external:edit")
    @PostMapping("/finding/{id}/update")
    public R<ExternalFinding> updateFinding(@PathVariable String id, @RequestBody FindingCmd cmd) {
        return R.ok(externalAuditAppService.updateFinding(id, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:external:edit")
    @PostMapping("/finding/{id}/status")
    public R<ExternalFinding> changeFindingStatus(@PathVariable String id, @RequestBody FindingStatusCmd cmd) {
        return R.ok(externalAuditAppService.changeFindingStatus(id, cmd, AuditOperator.name()));
    }

    @SaCheckPermission("audit:external:edit")
    @PostMapping("/finding/{id}/to-issue")
    public R<ExternalFinding> toIssue(@PathVariable String id) {
        return R.ok(externalAuditAppService.toIssue(id, AuditOperator.name()));
    }

    // ============ 认证映射（只读） ============

    @SaCheckPermission("audit:external:query")
    @GetMapping("/cert/list")
    public R<List<Certification>> listCertifications() {
        return R.ok(externalAuditAppService.listCertifications());
    }

    @SaCheckPermission("audit:external:query")
    @GetMapping("/cert/{certId}/controls")
    public R<List<CertControl>> listCertControls(@PathVariable String certId) {
        return R.ok(externalAuditAppService.listCertControls(certId));
    }
}
