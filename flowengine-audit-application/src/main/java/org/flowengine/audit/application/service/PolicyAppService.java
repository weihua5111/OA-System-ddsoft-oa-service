package org.flowengine.audit.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.PolicyCmd;
import org.flowengine.audit.application.dto.PolicyDetail;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.OrgProcess;
import org.flowengine.audit.domain.model.entity.PolicyDoc;
import org.flowengine.audit.domain.model.entity.PolicyProcess;
import org.flowengine.audit.domain.model.enums.PolicyStatus;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.PolicyQuery;
import org.flowengine.audit.domain.repository.PolicyRepository;
import org.flowengine.audit.domain.repository.ProcessRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 制度库应用服务：制度建档/修订/状态/删除、关联流程维护、到期提醒清单。
 */
@Service
@RequiredArgsConstructor
public class PolicyAppService {

    private static final Set<String> STATUSES = Set.of(
            PolicyStatus.DRAFT.getCode(), PolicyStatus.EFFECTIVE.getCode(),
            PolicyStatus.ABOLISHED.getCode(), PolicyStatus.EXPIRED.getCode());

    private final PolicyRepository policyRepository;

    private final ProcessRepository processRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    public PageData<PolicyDoc> page(PolicyQuery query) {
        return policyRepository.page(query == null ? new PolicyQuery() : query);
    }

    public PolicyDetail detail(String id) {
        PolicyDoc policy = requirePolicy(id);
        List<OrgProcess> processes = linkedProcesses(id);
        return new PolicyDetail(policy, processes);
    }

    /** 即将到期（含已过期）的现行制度清单，days 为提醒窗口天数，默认 30 天。 */
    public List<PolicyDoc> expiring(Integer days) {
        int window = days == null || days <= 0 ? 30 : days;
        return policyRepository.listExpiring(window);
    }

    @Transactional
    public PolicyDoc create(PolicyCmd cmd, String operator) {
        String name = requireName(cmd.name());
        String status = requireStatus(cmd.status());
        String code = hasText(cmd.code()) ? cmd.code().trim() : codeGenerator.nextPolicy();
        if (policyRepository.findByCode(code) != null) {
            throw new ServiceException("AUD-POL-409 制度编码已存在：" + code, 409);
        }
        LocalDateTime now = LocalDateTime.now();
        PolicyDoc policy = new PolicyDoc();
        policy.setId(newId());
        policy.setCode(code);
        policy.setName(name);
        policy.setCategory(hasText(cmd.category()) ? cmd.category().trim() : "OTHER");
        policy.setVersionNo(cmd.versionNo() == null ? 1 : cmd.versionNo());
        policy.setVersionLabel(cmd.versionLabel());
        policy.setStatus(status);
        policy.setEffectiveDate(cmd.effectiveDate());
        policy.setAbolishDate(cmd.abolishDate());
        policy.setExpireDate(cmd.expireDate());
        policy.setClauses(cmd.clauses());
        policy.setOwnerId(cmd.ownerId());
        policy.setOwnerName(cmd.ownerName());
        policy.setRemark(cmd.remark());
        policy.setCreatedBy(operator);
        policy.setCreatedAt(now);
        policy.setUpdatedBy(operator);
        policy.setUpdatedAt(now);
        policy.setVersion(1);
        policyRepository.insert(policy);
        replaceLinks(policy.getId(), cmd.processIds());
        opLogger.log("POLICY", "CREATE", policy.getId(), code, "新增制度：" + name, null, operator);
        return policy;
    }

    @Transactional
    public void update(String id, PolicyCmd cmd, String operator) {
        PolicyDoc policy = requirePolicy(id);
        if (PolicyStatus.ABOLISHED.getCode().equals(policy.getStatus())) {
            throw new ServiceException("AUD-POL-409 已废止的制度不可修改", 409);
        }
        policy.setName(requireName(cmd.name()));
        if (hasText(cmd.category())) {
            policy.setCategory(cmd.category().trim());
        }
        if (cmd.versionNo() != null) {
            policy.setVersionNo(cmd.versionNo());
        }
        policy.setVersionLabel(cmd.versionLabel());
        if (hasText(cmd.status())) {
            policy.setStatus(requireStatus(cmd.status()));
        }
        policy.setEffectiveDate(cmd.effectiveDate());
        policy.setAbolishDate(cmd.abolishDate());
        policy.setExpireDate(cmd.expireDate());
        policy.setClauses(cmd.clauses());
        policy.setOwnerId(cmd.ownerId());
        policy.setOwnerName(cmd.ownerName());
        policy.setRemark(cmd.remark());
        policy.setUpdatedBy(operator);
        policy.setUpdatedAt(LocalDateTime.now());
        policyRepository.update(policy);
        replaceLinks(id, cmd.processIds());
        opLogger.log("POLICY", "UPDATE", id, policy.getCode(), "修改制度：" + policy.getName(), null, operator);
    }

    @Transactional
    public void changeStatus(String id, String status, String operator) {
        PolicyDoc policy = requirePolicy(id);
        if (!hasText(status)) {
            throw new ServiceException("AUD-POL-400 目标状态不能为空", 400);
        }
        policy.setStatus(requireStatus(status));
        policy.setUpdatedBy(operator);
        policy.setUpdatedAt(LocalDateTime.now());
        policyRepository.update(policy);
        opLogger.log("POLICY", "STATUS", id, policy.getCode(), "制度状态 -> " + policy.getStatus(), null, operator);
    }

    @Transactional
    public void delete(String id, String operator) {
        PolicyDoc policy = requirePolicy(id);
        policyRepository.softDelete(id);
        opLogger.log("POLICY", "DELETE", id, policy.getCode(), "删除制度：" + policy.getName(), null, operator);
    }

    public List<OrgProcess> processList(String id) {
        requirePolicy(id);
        return linkedProcesses(id);
    }

    private void replaceLinks(String policyId, List<String> processIds) {
        List<PolicyProcess> links = new ArrayList<>();
        if (processIds != null) {
            int sort = 1;
            for (String processId : processIds) {
                if (!hasText(processId)) {
                    continue;
                }
                OrgProcess process = processRepository.findById(processId.trim());
                if (process == null) {
                    throw new ServiceException("AUD-POL-404 关联流程不存在：" + processId.trim(), 404);
                }
                PolicyProcess link = new PolicyProcess();
                link.setId(newId());
                link.setPolicyId(policyId);
                link.setProcessId(process.getId());
                link.setProcessCode(process.getCode());
                link.setProcessName(process.getName());
                link.setSort(sort++);
                links.add(link);
            }
        }
        policyRepository.replaceLinks(policyId, links);
    }

    private List<OrgProcess> linkedProcesses(String policyId) {
        List<PolicyProcess> links = policyRepository.listLinks(policyId);
        List<OrgProcess> processes = new ArrayList<>();
        for (PolicyProcess link : links) {
            OrgProcess process = processRepository.findById(link.getProcessId());
            if (process != null) {
                processes.add(process);
            }
        }
        return processes;
    }

    private PolicyDoc requirePolicy(String id) {
        PolicyDoc policy = policyRepository.findById(id);
        if (policy == null) {
            throw new ServiceException("AUD-POL-404 制度不存在", 404);
        }
        return policy;
    }

    private static String requireName(String name) {
        if (!hasText(name)) {
            throw new ServiceException("AUD-POL-400 制度名称不能为空", 400);
        }
        return name.trim();
    }

    private static String requireStatus(String status) {
        if (!hasText(status)) {
            return PolicyStatus.DRAFT.getCode();
        }
        String value = status.trim();
        if (!STATUSES.contains(value)) {
            throw new ServiceException("AUD-POL-400 制度状态仅支持 DRAFT/EFFECTIVE/ABOLISHED/EXPIRED", 400);
        }
        return value;
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
