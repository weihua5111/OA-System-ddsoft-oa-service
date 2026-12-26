package org.flowengine.audit.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.ChainNarrative;
import org.flowengine.audit.application.dto.ChainView;
import org.flowengine.audit.application.dto.NarrativeCmd;
import org.flowengine.audit.application.dto.NarrativeSaveCmd;
import org.flowengine.audit.application.dto.ProcessCmd;
import org.flowengine.audit.application.dto.ProcessDetail;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.Control;
import org.flowengine.audit.domain.model.entity.OrgProcess;
import org.flowengine.audit.domain.model.entity.PolicyDoc;
import org.flowengine.audit.domain.model.entity.PolicyProcess;
import org.flowengine.audit.domain.model.entity.ProcessNarrative;
import org.flowengine.audit.domain.model.entity.Risk;
import org.flowengine.audit.domain.model.enums.ProcessStatus;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.ProcessQuery;
import org.flowengine.audit.domain.repository.ControlRepository;
import org.flowengine.audit.domain.repository.PolicyRepository;
import org.flowengine.audit.domain.repository.ProcessRepository;
import org.flowengine.audit.domain.repository.RiskRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 流程与叙述应用服务：流程建档/修订/状态/删除、叙述维护、流程→风险→控制联动视图、关联制度查询。
 */
@Service
@RequiredArgsConstructor
public class ProcessAppService {

    private static final Set<String> STATUSES = Set.of(
            ProcessStatus.DRAFT.getCode(), ProcessStatus.ACTIVE.getCode(), ProcessStatus.ARCHIVED.getCode());

    private final ProcessRepository processRepository;

    private final PolicyRepository policyRepository;

    private final RiskRepository riskRepository;

    private final ControlRepository controlRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    public PageData<OrgProcess> page(ProcessQuery query) {
        return processRepository.page(query == null ? new ProcessQuery() : query);
    }

    public List<OrgProcess> options() {
        return processRepository.listOptions();
    }

    public ProcessDetail detail(String id) {
        OrgProcess process = requireProcess(id);
        List<ProcessNarrative> narratives = processRepository.listNarratives(id);
        List<PolicyDoc> policies = linkedPolicies(id);
        return new ProcessDetail(process, narratives, policies);
    }

    @Transactional
    public OrgProcess create(ProcessCmd cmd, String operator) {
        String name = requireName(cmd.name());
        String businessLine = hasText(cmd.businessLine()) ? cmd.businessLine().trim() : "OTHER";
        String status = requireStatus(cmd.status());
        String code = hasText(cmd.code()) ? cmd.code().trim() : codeGenerator.nextProcess();
        if (processRepository.findByCode(code) != null) {
            throw new ServiceException("AUD-PRC-409 流程编码已存在：" + code, 409);
        }
        LocalDateTime now = LocalDateTime.now();
        OrgProcess process = new OrgProcess();
        process.setId(newId());
        process.setCode(code);
        process.setName(name);
        process.setBusinessLine(businessLine);
        process.setFlowChartFile(cmd.flowChartFile());
        process.setFlowChartUrl(cmd.flowChartUrl());
        process.setKeyNodes(cmd.keyNodes());
        process.setInputDesc(cmd.inputDesc());
        process.setOutputDesc(cmd.outputDesc());
        process.setInvolvedSystems(cmd.involvedSystems());
        process.setOwnerId(cmd.ownerId());
        process.setOwnerName(cmd.ownerName());
        process.setVersionNo(1);
        process.setStatus(status);
        process.setRemark(cmd.remark());
        process.setCreatedBy(operator);
        process.setCreatedAt(now);
        process.setUpdatedBy(operator);
        process.setUpdatedAt(now);
        process.setVersion(1);
        processRepository.insert(process);
        opLogger.log("PROCESS", "CREATE", process.getId(), code, "新增流程：" + name, null, operator);
        return process;
    }

    @Transactional
    public void update(String id, ProcessCmd cmd, String operator) {
        OrgProcess process = requireProcess(id);
        if (ProcessStatus.ARCHIVED.getCode().equals(process.getStatus())) {
            throw new ServiceException("AUD-PRC-409 已归档的流程不可修改", 409);
        }
        process.setName(requireName(cmd.name()));
        if (hasText(cmd.businessLine())) {
            process.setBusinessLine(cmd.businessLine().trim());
        }
        if (hasText(cmd.status())) {
            process.setStatus(requireStatus(cmd.status()));
        }
        process.setFlowChartFile(cmd.flowChartFile());
        process.setFlowChartUrl(cmd.flowChartUrl());
        process.setKeyNodes(cmd.keyNodes());
        process.setInputDesc(cmd.inputDesc());
        process.setOutputDesc(cmd.outputDesc());
        process.setInvolvedSystems(cmd.involvedSystems());
        process.setOwnerId(cmd.ownerId());
        process.setOwnerName(cmd.ownerName());
        process.setRemark(cmd.remark());
        process.setUpdatedBy(operator);
        process.setUpdatedAt(LocalDateTime.now());
        processRepository.update(process);
        opLogger.log("PROCESS", "UPDATE", id, process.getCode(), "修改流程：" + process.getName(), null, operator);
    }

    @Transactional
    public void changeStatus(String id, String status, String reason, String operator) {
        OrgProcess process = requireProcess(id);
        if (!hasText(status)) {
            throw new ServiceException("AUD-PRC-400 目标状态不能为空", 400);
        }
        String target = requireStatus(status);
        String from = process.getStatus();
        process.setStatus(target);
        process.setUpdatedBy(operator);
        process.setUpdatedAt(LocalDateTime.now());
        processRepository.update(process);
        opLogger.log("PROCESS", "STATUS", id, process.getCode(),
                "流程状态 " + from + " -> " + target + (hasText(reason) ? "；原因：" + reason.trim() : ""), null, operator);
    }

    @Transactional
    public void delete(String id, String operator) {
        OrgProcess process = requireProcess(id);
        processRepository.softDelete(id);
        opLogger.log("PROCESS", "DELETE", id, process.getCode(), "删除流程：" + process.getName(), null, operator);
    }

    @Transactional
    public List<ProcessNarrative> saveNarratives(String id, NarrativeSaveCmd cmd, String operator) {
        requireProcess(id);
        List<NarrativeCmd> cmds = cmd == null || cmd.narratives() == null ? List.of() : cmd.narratives();
        List<ProcessNarrative> narratives = new ArrayList<>();
        int seq = 1;
        for (NarrativeCmd n : cmds) {
            ProcessNarrative narrative = new ProcessNarrative();
            narrative.setId(hasText(n.id()) ? n.id().trim() : newId());
            narrative.setProcessId(id);
            narrative.setSeq(n.seq() == null ? seq : n.seq());
            narrative.setNarrative(n.narrative());
            narrative.setRiskPoints(n.riskPoints());
            narrative.setControlPoints(n.controlPoints());
            narrative.setRiskIds(n.riskIds());
            narrative.setControlIds(n.controlIds());
            narrative.setRiskNames(resolveRiskNames(n.riskIds()));
            narrative.setControlNames(resolveControlNames(n.controlIds()));
            narrative.setCreatedBy(operator);
            narrative.setUpdatedBy(operator);
            narratives.add(narrative);
            seq++;
        }
        processRepository.replaceNarratives(id, narratives);
        opLogger.log("PROCESS", "NARRATIVE_SAVE", id, null, "保存流程叙述 " + narratives.size() + " 条", null, operator);
        return processRepository.listNarratives(id);
    }

    public ChainView chain(String id) {
        OrgProcess process = requireProcess(id);
        List<ProcessNarrative> narratives = processRepository.listNarratives(id);
        List<ChainNarrative> chain = new ArrayList<>();
        for (ProcessNarrative narrative : narratives) {
            List<Risk> risks = resolveRisks(narrative.getRiskIds());
            List<Control> controls = resolveControls(narrative.getControlIds());
            chain.add(new ChainNarrative(narrative, risks, controls));
        }
        return new ChainView(process, chain);
    }

    public List<PolicyDoc> policyList(String id) {
        requireProcess(id);
        return linkedPolicies(id);
    }

    private List<PolicyDoc> linkedPolicies(String processId) {
        List<PolicyProcess> links = processRepository.listPolicyLinks(processId);
        List<PolicyDoc> policies = new ArrayList<>();
        for (PolicyProcess link : links) {
            PolicyDoc policy = policyRepository.findById(link.getPolicyId());
            if (policy != null) {
                policies.add(policy);
            }
        }
        return policies;
    }

    private List<Risk> resolveRisks(String riskIds) {
        List<String> ids = splitIds(riskIds);
        List<Risk> risks = new ArrayList<>();
        for (String riskId : ids) {
            Risk risk = riskRepository.findById(riskId);
            if (risk != null) {
                risks.add(risk);
            }
        }
        return risks;
    }

    private List<Control> resolveControls(String controlIds) {
        List<String> ids = splitIds(controlIds);
        List<Control> controls = new ArrayList<>();
        for (String controlId : ids) {
            Control control = controlRepository.findById(controlId);
            if (control != null) {
                controls.add(control);
            }
        }
        return controls;
    }

    private String resolveRiskNames(String riskIds) {
        List<String> names = new ArrayList<>();
        for (Risk risk : resolveRisks(riskIds)) {
            names.add(risk.getName());
        }
        return String.join(";", names);
    }

    private String resolveControlNames(String controlIds) {
        List<String> names = new ArrayList<>();
        for (Control control : resolveControls(controlIds)) {
            names.add(control.getName());
        }
        return String.join(";", names);
    }

    private static List<String> splitIds(String ids) {
        if (!hasText(ids)) {
            return List.of();
        }
        Set<String> set = new LinkedHashSet<>();
        for (String part : Arrays.asList(ids.split(","))) {
            if (hasText(part)) {
                set.add(part.trim());
            }
        }
        return new ArrayList<>(set);
    }

    private OrgProcess requireProcess(String id) {
        OrgProcess process = processRepository.findById(id);
        if (process == null) {
            throw new ServiceException("AUD-PRC-404 流程不存在", 404);
        }
        return process;
    }

    private static String requireName(String name) {
        if (!hasText(name)) {
            throw new ServiceException("AUD-PRC-400 流程名称不能为空", 400);
        }
        return name.trim();
    }

    private static String requireStatus(String status) {
        if (!hasText(status)) {
            return ProcessStatus.DRAFT.getCode();
        }
        String value = status.trim();
        if (!STATUSES.contains(value)) {
            throw new ServiceException("AUD-PRC-400 流程状态仅支持 DRAFT/ACTIVE/ARCHIVED", 400);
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
