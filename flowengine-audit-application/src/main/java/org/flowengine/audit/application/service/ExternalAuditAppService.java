package org.flowengine.audit.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.AccessCmd;
import org.flowengine.audit.application.dto.FindingCmd;
import org.flowengine.audit.application.dto.FindingStatusCmd;
import org.flowengine.audit.application.dto.RequestCmd;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.CertControl;
import org.flowengine.audit.domain.model.entity.Certification;
import org.flowengine.audit.domain.model.entity.ExternalAccess;
import org.flowengine.audit.domain.model.entity.ExternalFinding;
import org.flowengine.audit.domain.model.entity.ExternalRequest;
import org.flowengine.audit.domain.model.enums.ExternalAccessStatus;
import org.flowengine.audit.domain.model.enums.ExternalFindingStatus;
import org.flowengine.audit.domain.model.enums.ExternalRequestStatus;
import org.flowengine.audit.domain.model.enums.ToIssueStatus;
import org.flowengine.audit.domain.model.query.ExternalAccessQuery;
import org.flowengine.audit.domain.model.query.ExternalFindingQuery;
import org.flowengine.audit.domain.model.query.ExternalRequestQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.repository.CertificationRepository;
import org.flowengine.audit.domain.repository.ExternalRepository;
import org.flowengine.audit.domain.rule.DeficiencyDeadlineRule;
import org.flowengine.audit.domain.rule.ExternalAccessRule;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 外部审计协同应用服务：授权最小权限与有效期、PBC 需求流转、外审发现跟踪、认证映射查询。
 */
@Service
@RequiredArgsConstructor
public class ExternalAuditAppService {

    private final ExternalRepository externalRepository;

    private final CertificationRepository certificationRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    private final ObjectMapper objectMapper;

    // ============ 外审授权 ============

    public PageData<ExternalAccess> accessPage(ExternalAccessQuery query) {
        return externalRepository.accessPage(query == null ? new ExternalAccessQuery() : query);
    }

    public ExternalAccess accessDetail(String id) {
        return requireAccess(id);
    }

    @Transactional
    public ExternalAccess createAccess(AccessCmd cmd, String operator) {
        if (cmd == null || !hasText(cmd.applicantName())) {
            throw new ServiceException("AUD-EXT-400 外部人员姓名不能为空", 400);
        }
        if (cmd.expiresAt() == null) {
            throw new ServiceException("AUD-EXT-400 授权有效期不能为空", 400);
        }
        LocalDateTime now = LocalDateTime.now();
        ExternalAccess access = new ExternalAccess();
        access.setId(newId());
        access.setApplicantName(cmd.applicantName().trim());
        access.setAgencyName(cmd.agencyName());
        access.setAccountName(hasText(cmd.accountName()) ? cmd.accountName() : codeGenerator.nextExtAcc().toLowerCase());
        access.setPurpose(cmd.purpose());
        access.setResourceScope(cmd.resourceScope());
        access.setScopeText(cmd.scopeText());
        access.setReadonly(cmd.readonly() == null ? 1 : cmd.readonly());
        access.setDownloadLimit(cmd.downloadLimit() == null ? 0 : cmd.downloadLimit());
        access.setWatermarkText(hasText(cmd.watermarkText()) ? cmd.watermarkText() : "外审-" + access.getApplicantName());
        access.setExpiresAt(cmd.expiresAt());
        access.setStatus(ExternalAccessStatus.ACTIVE.getCode());
        access.setRemark(cmd.remark());
        access.setCreatedBy(operator);
        access.setCreatedAt(now);
        access.setUpdatedBy(operator);
        access.setUpdatedAt(now);
        access.setVersion(1);
        externalRepository.insertAccess(access);
        opLogger.log("EXT-ACCESS", "CREATE", access.getId(), access.getAccountName(),
                "新增外审授权：" + access.getApplicantName() + " / " + access.getAgencyName(),
                Map.of("expiresAt", String.valueOf(access.getExpiresAt())), operator);
        return access;
    }

    @Transactional
    public ExternalAccess updateAccess(String id, AccessCmd cmd, String operator) {
        ExternalAccess access = requireAccess(id);
        if (!ExternalAccessStatus.ACTIVE.getCode().equals(access.getStatus())) {
            throw new ServiceException("AUD-EXT-409 非有效授权不可修改", 409);
        }
        access.setApplicantName(hasText(cmd.applicantName()) ? cmd.applicantName().trim() : access.getApplicantName());
        access.setAgencyName(cmd.agencyName());
        access.setPurpose(cmd.purpose());
        access.setResourceScope(cmd.resourceScope());
        access.setScopeText(cmd.scopeText());
        access.setReadonly(cmd.readonly() == null ? access.getReadonly() : cmd.readonly());
        access.setDownloadLimit(cmd.downloadLimit() == null ? access.getDownloadLimit() : cmd.downloadLimit());
        access.setWatermarkText(cmd.watermarkText());
        if (cmd.expiresAt() != null) {
            access.setExpiresAt(cmd.expiresAt());
        }
        access.setRemark(cmd.remark());
        access.setUpdatedBy(operator);
        access.setUpdatedAt(LocalDateTime.now());
        externalRepository.updateAccess(access);
        opLogger.log("EXT-ACCESS", "UPDATE", id, access.getAccountName(), "修改外审授权", null, operator);
        return access;
    }

    @Transactional
    public ExternalAccess revokeAccess(String id, String operator) {
        ExternalAccess access = requireAccess(id);
        if (ExternalAccessStatus.REVOKED.getCode().equals(access.getStatus())) {
            throw new ServiceException("AUD-EXT-409 授权已撤销", 409);
        }
        access.setStatus(ExternalAccessStatus.REVOKED.getCode());
        access.setRevokedAt(LocalDateTime.now());
        access.setUpdatedBy(operator);
        access.setUpdatedAt(LocalDateTime.now());
        externalRepository.updateAccess(access);
        opLogger.log("EXT-ACCESS", "REVOKE", id, access.getAccountName(), "撤销外审授权：" + access.getApplicantName(), null, operator);
        return access;
    }

    @Transactional
    public Map<String, Object> expireScan(String operator) {
        LocalDateTime now = LocalDateTime.now();
        int recycled = 0;
        List<ExternalAccess> expired = new ArrayList<>();
        for (ExternalAccess access : externalRepository.listActiveAccess()) {
            if (access.getExpiresAt() != null && now.isAfter(access.getExpiresAt())) {
                access.setStatus(ExternalAccessStatus.EXPIRED.getCode());
                access.setRevokedAt(now);
                access.setUpdatedBy(operator);
                access.setUpdatedAt(now);
                externalRepository.updateAccess(access);
                recycled++;
                expired.add(access);
                opLogger.log("EXT-ACCESS", "EXPIRE", access.getId(), access.getAccountName(),
                        "授权到期自动回收：" + access.getApplicantName(), null, operator);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("recycled", recycled);
        result.put("expiredIds", expired.stream().map(ExternalAccess::getId).toList());
        return result;
    }

    public Map<String, Object> checkAccess(String accessId, String scope) {
        ExternalAccess access = requireAccess(accessId);
        List<String> granted = parseScopes(access.getResourceScope());
        boolean active = ExternalAccessRule.isActive(access.getStatus(), access.getExpiresAt(), LocalDateTime.now());
        boolean allowed = active && ExternalAccessRule.scopeAllowed(granted, scope);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("accessId", access.getId());
        result.put("accountName", access.getAccountName());
        result.put("active", active);
        result.put("scope", scope);
        result.put("allowed", allowed);
        if (!allowed) {
            opLogger.log("EXT-ACCESS", "DENY", access.getId(), access.getAccountName(),
                    "越范围访问被拒绝：scope=" + scope, Map.of("granted", granted), "system");
            throw new ServiceException("AWED-EXT-403 授权已失效或超出授权资源范围", 403);
        }
        access.setLastAccessAt(LocalDateTime.now());
        externalRepository.updateAccess(access);
        return result;
    }

    // ============ PBC 需求 ============

    public PageData<ExternalRequest> requestPage(ExternalRequestQuery query) {
        return externalRepository.requestPage(query == null ? new ExternalRequestQuery() : query);
    }

    @Transactional
    public ExternalRequest createRequest(RequestCmd cmd, String operator) {
        if (cmd == null || !hasText(cmd.title())) {
            throw new ServiceException("AUD-EXT-400 需求标题不能为空", 400);
        }
        LocalDateTime now = LocalDateTime.now();
        ExternalRequest request = new ExternalRequest();
        request.setId(newId());
        request.setRequestCode(codeGenerator.nextExtReq());
        request.setTitle(cmd.title().trim());
        request.setCategory(cmd.category());
        request.setPeriod(cmd.period());
        request.setDeadline(cmd.deadline());
        request.setStatus(ExternalRequestStatus.UPLOADING.getCode());
        request.setRequester(cmd.requester());
        request.setProvider(cmd.provider());
        request.setIsOverdue(DeficiencyDeadlineRule.isOverdue(cmd.deadline(), now) ? 1 : 0);
        request.setRemark(cmd.remark());
        request.setCreatedBy(operator);
        request.setCreatedAt(now);
        request.setUpdatedBy(operator);
        request.setUpdatedAt(now);
        request.setVersion(1);
        externalRepository.insertRequest(request);
        opLogger.log("EXT-REQ", "CREATE", request.getId(), request.getRequestCode(), "新增 PBC 需求：" + request.getTitle(), null, operator);
        return request;
    }

    @Transactional
    public ExternalRequest uploadRequest(String id, String operator) {
        ExternalRequest request = requireRequest(id);
        request.setStatus(ExternalRequestStatus.UPLOADED.getCode());
        request.setUploadedAt(LocalDateTime.now());
        request.setUpdatedBy(operator);
        request.setUpdatedAt(LocalDateTime.now());
        externalRepository.updateRequest(request);
        opLogger.log("EXT-REQ", "UPLOAD", id, request.getRequestCode(), "资料已上传", null, operator);
        return request;
    }

    @Transactional
    public ExternalRequest receiveRequest(String id, String operator) {
        ExternalRequest request = requireRequest(id);
        if (!ExternalRequestStatus.UPLOADED.getCode().equals(request.getStatus())) {
            throw new ServiceException("AUD-EXT-409 仅已上传的需求可签收", 409);
        }
        request.setStatus(ExternalRequestStatus.RECEIVED.getCode());
        request.setReceivedAt(LocalDateTime.now());
        request.setUpdatedBy(operator);
        request.setUpdatedAt(LocalDateTime.now());
        externalRepository.updateRequest(request);
        opLogger.log("EXT-REQ", "RECEIVE", id, request.getRequestCode(), "资料已签收", null, operator);
        return request;
    }

    @Transactional
    public ExternalRequest confirmRequest(String id, String operator) {
        ExternalRequest request = requireRequest(id);
        if (!ExternalRequestStatus.RECEIVED.getCode().equals(request.getStatus())) {
            throw new ServiceException("AUD-EXT-409 仅已签收的需求可确认", 409);
        }
        request.setStatus(ExternalRequestStatus.CONFIRMED.getCode());
        request.setConfirmedAt(LocalDateTime.now());
        request.setUpdatedBy(operator);
        request.setUpdatedAt(LocalDateTime.now());
        externalRepository.updateRequest(request);
        opLogger.log("EXT-REQ", "CONFIRM", id, request.getRequestCode(), "资料完整性已确认", null, operator);
        return request;
    }

    // ============ 外审发现 ============

    public PageData<ExternalFinding> findingPage(ExternalFindingQuery query) {
        return externalRepository.findingPage(query == null ? new ExternalFindingQuery() : query);
    }

    @Transactional
    public ExternalFinding createFinding(FindingCmd cmd, String operator) {
        if (cmd == null || !hasText(cmd.title())) {
            throw new ServiceException("AUD-EXT-400 发现标题不能为空", 400);
        }
        LocalDateTime now = LocalDateTime.now();
        ExternalFinding finding = new ExternalFinding();
        finding.setId(newId());
        finding.setFindingCode(codeGenerator.nextExtFnd());
        finding.setTitle(cmd.title().trim());
        finding.setSourceType(hasText(cmd.sourceType()) ? cmd.sourceType() : "EXTERNAL_AUDIT");
        finding.setPeriodStart(cmd.periodStart());
        finding.setPeriodEnd(cmd.periodEnd());
        finding.setAmount(cmd.amount() == null ? java.math.BigDecimal.ZERO : cmd.amount());
        finding.setAmountType(cmd.amountType());
        finding.setDescription(cmd.description());
        finding.setOwnerDept(cmd.ownerDept());
        finding.setOwnerName(cmd.ownerName());
        finding.setStatus(hasText(cmd.status()) ? cmd.status() : ExternalFindingStatus.OPEN.getCode());
        finding.setToIssueStatus(ToIssueStatus.NONE.getCode());
        finding.setRemark(cmd.remark());
        finding.setCreatedBy(operator);
        finding.setCreatedAt(now);
        finding.setUpdatedBy(operator);
        finding.setUpdatedAt(now);
        finding.setVersion(1);
        externalRepository.insertFinding(finding);
        opLogger.log("EXT-FND", "CREATE", finding.getId(), finding.getFindingCode(), "登记外审发现：" + finding.getTitle(), null, operator);
        return finding;
    }

    @Transactional
    public ExternalFinding updateFinding(String id, FindingCmd cmd, String operator) {
        ExternalFinding finding = requireFinding(id);
        if (cmd == null) {
            throw new ServiceException("AUD-EXT-400 入参不能为空", 400);
        }
        finding.setTitle(hasText(cmd.title()) ? cmd.title().trim() : finding.getTitle());
        finding.setSourceType(cmd.sourceType() == null ? finding.getSourceType() : cmd.sourceType());
        finding.setPeriodStart(cmd.periodStart());
        finding.setPeriodEnd(cmd.periodEnd());
        finding.setAmount(cmd.amount() == null ? finding.getAmount() : cmd.amount());
        finding.setAmountType(cmd.amountType());
        finding.setDescription(cmd.description());
        finding.setOwnerDept(cmd.ownerDept());
        finding.setOwnerName(cmd.ownerName());
        finding.setRemark(cmd.remark());
        finding.setUpdatedBy(operator);
        finding.setUpdatedAt(LocalDateTime.now());
        externalRepository.updateFinding(finding);
        opLogger.log("EXT-FND", "UPDATE", id, finding.getFindingCode(), "修改外审发现", null, operator);
        return finding;
    }

    @Transactional
    public ExternalFinding changeFindingStatus(String id, FindingStatusCmd cmd, String operator) {
        ExternalFinding finding = requireFinding(id);
        if (cmd == null || !hasText(cmd.status())) {
            throw new ServiceException("AUD-EXT-400 状态不能为空", 400);
        }
        if (ExternalFindingStatus.fromCode(cmd.status()) == null) {
            throw new ServiceException("AUD-EXT-400 非法发现状态：" + cmd.status(), 400);
        }
        finding.setStatus(cmd.status());
        if (ExternalFindingStatus.CLOSED.getCode().equals(cmd.status())) {
            finding.setClosedAt(LocalDateTime.now());
        }
        finding.setUpdatedBy(operator);
        finding.setUpdatedAt(LocalDateTime.now());
        externalRepository.updateFinding(finding);
        opLogger.log("EXT-FND", "STATUS", id, finding.getFindingCode(),
                "发现状态 → " + cmd.status() + (hasText(cmd.note()) ? "；说明：" + cmd.note().trim() : ""), null, operator);
        return finding;
    }

    @Transactional
    public ExternalFinding toIssue(String id, String operator) {
        ExternalFinding finding = requireFinding(id);
        // W5 问题台账表尚未建设：先标记待转状态并留扩展点，不建 W5 表、不写 issue_id。
        finding.setToIssueStatus(ToIssueStatus.PENDING.getCode());
        finding.setUpdatedBy(operator);
        finding.setUpdatedAt(LocalDateTime.now());
        externalRepository.updateFinding(finding);
        opLogger.log("EXT-FND", "TO_ISSUE", id, finding.getFindingCode(),
                "外审发现标记待转 W5 问题台账（W5 表未建，预留 issue_id 扩展点）", null, operator);
        return finding;
    }

    // ============ 认证映射（只读） ============

    public List<Certification> listCertifications() {
        return certificationRepository.listAll();
    }

    public List<CertControl> listCertControls(String certId) {
        return certificationRepository.listControls(certId);
    }

    private ExternalAccess requireAccess(String id) {
        ExternalAccess access = externalRepository.findAccessById(id);
        if (access == null) {
            throw new ServiceException("AUD-EXT-404 外审授权不存在", 404);
        }
        return access;
    }

    private ExternalRequest requireRequest(String id) {
        ExternalRequest request = externalRepository.findRequestById(id);
        if (request == null) {
            throw new ServiceException("AUD-EXT-404 PBC 需求不存在", 404);
        }
        return request;
    }

    private ExternalFinding requireFinding(String id) {
        ExternalFinding finding = externalRepository.findFindingById(id);
        if (finding == null) {
            throw new ServiceException("AUD-EXT-404 外审发现不存在", 404);
        }
        return finding;
    }

    private List<String> parseScopes(String resourceScope) {
        if (!hasText(resourceScope)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(resourceScope, new TypeReference<List<String>>() {
            });
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
