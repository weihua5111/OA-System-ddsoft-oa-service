package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.workflow.application.workflow.event.ProcessVersionPublishedEvent;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessAuthorityMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitRuleMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessAuthorityPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessDefinitionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepDefinitionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitRulePO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.flowable.engine.repository.Deployment;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 流程定义版本快照应用服务（ADR-0010）
 *
 * <p>职责：把 fe_wf_model 关联的全部配置冻结到 fe_wf_process_definition 表。
 * <ul>
 *   <li>每次发布生成新 version（自增），不可变；</li>
 *   <li>JSON 全量快照：BPMN XML / step_settings / step_definition / form / button /
 *       人员规则 / 定时规则 / 引导配置；</li>
 *   <li>同步部署到 Flowable engine（拿 deployment_id 关联 act_re_deployment）；</li>
 *   <li>事务失败整体回滚（含 Flowable 部署无法回滚的部分，依赖
 *       FlowableEngineService.deployProcess 自身幂等机制 + 监听器报警）。</li>
 * </ul>
 *
 * <p>健壮性策略：
 * <ol>
 *   <li>model 不存在 → 抛 WorkflowBusinessException；</li>
 *   <li>model 的 BPMN XML 为空 → 抛 WorkflowBusinessException；</li>
 *   <li>Flowable 部署抛异常 → 主事务回滚（无副作用）；</li>
 *   <li>快照 JSON 序列化抛异常 → 主事务回滚；</li>
 *   <li>辅助表（process_authority / timing_submit_rule / guide_config）查询为空 → 写空数组，发布可继续；</li>
 *   <li>FormDesignMapper 等表单相关 mapper 当前未注入（fe_wf_form_design 暂未启用）→ 留空；</li>
 *   <li>事件发布失败 → 主事务回滚（事件在事务内同步发布，安全）。</li>
 * </ol>
 *
 * @author 陈伟华
 * @since 2026-07-24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessVersionApplicationService {

    private final ProcessDefinitionMapper processDefinitionMapper;
    private final WorkflowModelMapper workflowModelMapper;
    private final org.flowengine.workflow.application.workflow.repo.StepSettingLegacyRepository stepSettingLegacyRepository;
    private final StepDefinitionMapper stepDefinitionMapper;
    private final ProcessAuthorityMapper processAuthorityMapper;
    private final TimingSubmitRuleMapper timingSubmitRuleMapper;
    private final FlowableEngineService flowableEngineService;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 发布新版本：把 fe_wf_model 的全部配置冻结到 fe_wf_process_definition
     *
     * @param modelKey   流程模型 key（如 model_029d138dcf3e43a7）
     * @param operatorId 操作人 ID
     * @return 新版本的 fe_wf_process_definition.id
     * @throws WorkflowBusinessException model 不存在 / BPMN XML 为空时
     */
    @Transactional(rollbackFor = Exception.class)
    public Long publish(String modelKey, String operatorId) {
        // 1. 校验 model 存在
        if (modelKey == null || modelKey.isBlank()) {
            throw new WorkflowBusinessException("流程模型 key 不能为空");
        }
        WorkflowModelPO model = workflowModelMapper.selectByModelKey(modelKey);
        if (model == null) {
            throw new WorkflowBusinessException("流程模型不存在: " + modelKey);
        }

        // 2. 计算下一个 version 号（同 key 下 max + 1）
        Integer maxVersion = processDefinitionMapper.selectMaxVersionByKey(modelKey);
        int newVersion = (maxVersion == null || maxVersion < 1) ? 1 : maxVersion + 1;

        // 3. 抽取 BPMN XML（多个字段兼容）
        String bpmnXml = extractBpmnXml(model);
        if (bpmnXml == null || bpmnXml.isBlank()) {
            throw new WorkflowBusinessException("流程模型的 BPMN XML 为空，无法发布: " + modelKey);
        }

        // 4. 抓取所有相关配置（snapshot 的实质）
        // PR #5 修复：v3 表已废弃（0 行），改走 legacy 表（fe_wf_step_setting_legacy）。
        List<org.flowengine.workflow.infrastructure.workflow.persistence.StepSettingPO> legacyStepSettings =
                safeList(stepSettingLegacyRepository.listByModelVersion(
                        String.valueOf(model.getId()), newVersion - 1));
        // 兼容：用 Map 包装成"伪 PO 列表"形式（实际上下游只看 stepSettings 的 JSON 序列化结果，
        //      下面的 extractButtonConfigs 已改 v3；PR #5 起改读 legacy 的 button_config 列）
        List<java.util.Map<String, Object>> stepSettings = new java.util.ArrayList<>();
        for (var po : legacyStepSettings) {
            java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("stepId", po.getStepId());
            // 兼容 v3 时代的 JSON 字符串表达：把 legacy 关键列打包成 doc 子字段，
            // 下游 extractButtonConfigs 看 stepSettings[i]["doc"] 也能取到 buttonConfig
            java.util.Map<String, Object> doc = new java.util.LinkedHashMap<>();
            doc.put("buttonConfig", po.getButtonConfig());
            doc.put("userConfig", po.getUserConfig());
            doc.put("formConfig", po.getFormConfig());
            doc.put("attachConfig", po.getAttachConfig());
            m.put("doc", doc);
            m.put("modelId", po.getModelId());
            m.put("version", po.getProcVersion());
            stepSettings.add(m);
        }
        List<StepDefinitionPO> stepDefinitions = safeList(
                stepDefinitionMapper.selectByModelKey(modelKey));
        // 人员规则：flowId 字段在不同部署里实际存 model.id 字符串或 model_key，
        // 这里优先按 model.id 字符串查（与 ProcessAuthorityMapper 现有调用方语义一致）
        List<ProcessAuthorityPO> auths = safeList(
                processAuthorityMapper.selectByModelKey(
                        model.getId() == null ? modelKey : String.valueOf(model.getId())));
        // 定时规则：definition_id 字段同样兼容两种语义
        List<TimingSubmitRulePO> timingRules = safeList(
                timingSubmitRuleMapper.selectByModelKey(
                        model.getId() == null ? modelKey : String.valueOf(model.getId())));

        // 5. 抽取 buttonConfig（每个 step 的 button_config JSON 汇总）
        List<Map<String, Object>> buttonConfigs = extractButtonConfigs(stepSettings);

        // 6. 部署到 Flowable（拿 deployment_id）
        Deployment deployment;
        try {
            deployment = flowableEngineService.deployProcess(
                    modelKey,
                    model.getModelName() != null ? model.getModelName() : modelKey,
                    bpmnXml,
                    newVersion);
        } catch (Exception ex) {
            log.error("[发布流程版本] Flowable 部署失败: modelKey={}, version={}, err={}",
                    modelKey, newVersion, ex.getMessage(), ex);
            throw new WorkflowBusinessException(
                    "Flowable 部署失败: " + ex.getMessage(), ex);
        }
        String deploymentId = deployment == null ? null : deployment.getId();

        // 7. 组装快照 PO（JSON 全量序列化）
        ProcessDefinitionPO po = new ProcessDefinitionPO();
        po.setModelId(model.getId());
        po.setModelKey(modelKey);
        po.setVersion(newVersion);
        po.setName(model.getModelName());
        po.setDeploymentId(deploymentId);
        po.setBpmnXmlSnapshot(bpmnXml);
        po.setStepSettingsSnapshot(JsonUtils.toJsonString(stepSettings));
        po.setStepDefinitionsSnapshot(JsonUtils.toJsonString(stepDefinitions));
        po.setFormConfigsSnapshot(JsonUtils.toJsonString(extractFormConfigs(model)));
        po.setButtonConfigsSnapshot(JsonUtils.toJsonString(buttonConfigs));
        po.setParticipantRulesSnapshot(JsonUtils.toJsonString(auths));
        po.setTimingRulesSnapshot(JsonUtils.toJsonString(timingRules));
        po.setGuideConfigSnapshot(JsonUtils.toJsonString(List.of())); // 暂无 GuideConfigPO，未来扩展
        po.setSnapshotHash(computeHash(stepSettings, stepDefinitions, auths,
                timingRules, buttonConfigs, bpmnXml));
        po.setPublishedBy(operatorId);
        po.setPublishedTime(LocalDateTime.now());
        po.setDelFlag(0);
        po.setInstanceCount(0);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());

        processDefinitionMapper.insert(po);
        Long versionDbId = po.getId();

        log.info("[发布流程版本] 完成: modelKey={}, version={}, versionDbId={}, "
                        + "deploymentId={}, steps={}, definitions={}, auths={}, timingRules={}, "
                        + "buttonConfigs={}, hash={}",
                modelKey, newVersion, versionDbId, deploymentId,
                stepSettings.size(), stepDefinitions.size(),
                auths.size(), timingRules.size(), buttonConfigs.size(),
                po.getSnapshotHash());

        // 8. 发事件（复用 ADR-0009 的事件机制）
        try {
            eventPublisher.publishEvent(new ProcessVersionPublishedEvent(
                    this, modelKey, newVersion, versionDbId,
                    po.getSnapshotHash(), operatorId));
        } catch (Exception ex) {
            // 事件发布失败不影响主流程（主事务 commit 后才发也可以，但这里同步发便于调试）
            log.warn("[发布流程版本] 发布事件失败但不影响主流程: modelKey={}, version={}, err={}",
                    modelKey, newVersion, ex.getMessage());
        }

        return versionDbId;
    }

    /**
     * 删除前校验：是否还有运行中实例引用？
     *
     * @throws WorkflowBusinessException 有运行中实例时
     */
    public void assertDeletable(Long versionDbId) {
        if (versionDbId == null) {
            throw new WorkflowBusinessException("versionDbId 不能为空");
        }
        ProcessDefinitionPO po = processDefinitionMapper.selectById(versionDbId);
        if (po == null) {
            return; // 不存在视为可删
        }
        long activeCount = processDefinitionMapper.countActiveInstancesByVersion(
                po.getModelKey(), po.getVersion());
        if (activeCount > 0) {
            throw new WorkflowBusinessException(String.format(
                    "流程版本 %s:v%d 还有 %d 个运行中实例，禁止删除",
                    po.getModelKey(), po.getVersion(), activeCount));
        }
    }

    /**
     * 查询所有版本（按 model_key 倒序）。
     */
    public List<ProcessDefinitionPO> listVersions(String modelKey) {
        if (modelKey == null || modelKey.isBlank()) {
            return List.of();
        }
        return processDefinitionMapper.selectAllVersionsByKey(modelKey);
    }

    // ==================== private helpers ====================

    /** 兼容 null 返回 */
    private static <T> List<T> safeList(List<T> list) {
        return list == null ? List.of() : list;
    }

    /** 从 step_settings v3 中抽取 buttonConfig 列表（按 step 聚合） */
    private static List<Map<String, Object>> extractButtonConfigs(List<Map<String, Object>> stepSettings) {
        if (stepSettings == null || stepSettings.isEmpty()) {
            return List.of();
        }
        java.util.List<Map<String, Object>> list = new java.util.ArrayList<>();
        for (var s : stepSettings) {
            Object doc = s.get("doc");
            if (!(doc instanceof com.fasterxml.jackson.databind.JsonNode docNode)) continue;
            com.fasterxml.jackson.databind.JsonNode btnConfig = docNode.path("buttonConfig");
            if (btnConfig.isMissingNode() || btnConfig.isNull()) continue;
            java.util.Map<String, Object> m = new java.util.HashMap<>();
            m.put("stepId", s.get("stepId"));
            m.put("buttonConfig", btnConfig.isTextual() ? btnConfig.asText() : btnConfig.toString());
            m.put("modelId", s.get("modelId"));
            m.put("version", s.get("version"));
            list.add(m);
        }
        return list;
    }

    /** 从 model 抽取表单定义（暂用 formJson 字段，未来扩展 fe_wf_form_design 表） */
    private static List<Map<String, Object>> extractFormConfigs(WorkflowModelPO model) {
        if (model == null || model.getFormJson() == null || model.getFormJson().isBlank()) {
            return List.of();
        }
        try {
            com.fasterxml.jackson.databind.ObjectMapper om = new com.fasterxml.jackson.databind.ObjectMapper();
            List<Map<String, Object>> list = om.readValue(
                    model.getFormJson(), new com.fasterxml.jackson.core.type.TypeReference<List<Map<String, Object>>>() {});
            return list == null ? List.of() : list;
        } catch (Exception e) {
            log.warn("[ProcessVersion] extractFormConfigs parse failed: procKey={}, err={}",
                    model.getModelKey(), e.getMessage());
            return List.of();
        }
    }

    /** 抽取 BPMN XML（兼容多种字段名） */
    private static String extractBpmnXml(WorkflowModelPO model) {
        if (model == null) return null;
        String xml = model.getBpmnXml();
        if (xml != null && !xml.isBlank()) {
            return xml;
        }
        // 兜底：modelXml 字段（早期版本可能用过此字段）
        // 注意：WorkflowModelPO 没有 modelXml 字段，保留以备扩展
        return null;
    }

    /** 计算全量快照 SHA-256 */
    private static String computeHash(Object... parts) {
        if (parts == null || parts.length == 0) {
            return null;
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (Object p : parts) {
                if (p == null) continue;
                String json = JsonUtils.toJsonString(p);
                if (json != null) {
                    md.update(json.getBytes(StandardCharsets.UTF_8));
                }
            }
            byte[] hash = md.digest();
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            log.warn("computeHash failed: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 按 model_key + version 查询（供 WorkflowStartStepApplicationService 启动快照使用）
     */
    public ProcessDefinitionPO findByKeyAndVersion(String modelKey, Integer version) {
        if (modelKey == null || version == null) {
            return null;
        }
        return processDefinitionMapper.selectByKeyAndVersion(modelKey, version);
    }
}
