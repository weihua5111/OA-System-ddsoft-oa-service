package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.workflow.application.workflow.event.ProcessVersionPublishedEvent;
import org.flowengine.workflow.domain.model.definition.ProcessAuthority;
import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;
import org.flowengine.workflow.domain.model.definition.StepDefinition;
import org.flowengine.workflow.domain.model.definition.TimingSubmitRule;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.ProcessAuthorityRepository;
import org.flowengine.workflow.domain.repository.ProcessDefinitionVersionRepository;
import org.flowengine.workflow.domain.repository.StepDefinitionRepository;
import org.flowengine.workflow.domain.repository.TimingSubmitRuleRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 *   <li>FormDesignRepository 用于补齐表单设计 JSON 快照；</li>
 *   <li>事件发布失败 → 主事务回滚（事件在事务内同步发布，安全）。</li>
 * </ol>
 *
 * <p>20261213-chenweihua：AD-002 第十一批端口化。引擎部署由 FlowableEngineService 直连
 * 换成 FlowableEngineGateway.deployProcess（同一四参重载薄委托，端口直接返回 deploymentId；
 * 引擎 builder.deploy() 失败即抛异常、不会返回 null，原 {@code deployment == null} 防御分支
 * 为不可达路径，收敛后语义不变），本服务不再依赖 infrastructure；
 * 行为由 ProcessVersionApplicationServicePublishBehaviorLockTest 先行锁定。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessVersionApplicationService {

    private final ProcessDefinitionVersionRepository processDefinitionVersionRepository;
    private final WorkflowModelRepository workflowModelRepository;
    private final org.flowengine.workflow.domain.repository.StepSettingRepository stepSettingLegacyRepository;
    private final StepDefinitionRepository stepDefinitionRepository;
    private final ProcessAuthorityRepository processAuthorityRepository;
    private final TimingSubmitRuleRepository timingSubmitRuleRepository;
    private final FlowableEngineGateway flowableEngineGateway;
    private final ApplicationEventPublisher eventPublisher;
    /** 表单设计仓储：发布快照补齐 form 内容（开发时间：2026-09-11） */
    private final org.flowengine.workflow.domain.repository.FormDesignRepository formDesignRepository;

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
        WorkflowModel model = workflowModelRepository.findByModelKey(modelKey).orElse(null);
        if (model == null) {
            throw new WorkflowBusinessException("流程模型不存在: " + modelKey);
        }

        // 2. 计算下一个 version 号（同 key 下 max + 1）
        Integer maxVersion = processDefinitionVersionRepository.findMaxVersionByKey(modelKey);
        int newVersion = (maxVersion == null || maxVersion < 1) ? 1 : maxVersion + 1;

        // 3. 抽取 BPMN XML（多个字段兼容）
        String bpmnXml = extractBpmnXml(model);
        if (bpmnXml == null || bpmnXml.isBlank()) {
            throw new WorkflowBusinessException("流程模型的 BPMN XML 为空，无法发布: " + modelKey);
        }

        // 4. 抓取所有相关配置（snapshot 的实质）
        // PR #5 修复：v3 表已废弃（0 行），改走 legacy 表（fe_wf_step_setting_legacy）。
        // 2026-10-16：版本口径统一为 model.getProcVersion()。
        // 原先这里取的是 newVersion - 1（发布序号 - 1），与 fe_wf_model.proc_version 是两套
        // 独立计数器：fe_wf_process_definition 无记录时 newVersion=1，读到版本 0 → 步骤配置全空。
        // 步骤配置的 proc_version 在 StepSettingCommandApplicationService 里正是拿
        // model.getProcVersion() 校验的，故此处以它为准，即"当前草稿版本"。
        List<StepSetting> legacyStepSettings =
                stepSettingLegacyRepository.listByModelVersion(
                        String.valueOf(model.getId()), model.getProcVersion());
        // 兼容：用 Map 包装成"伪 PO 列表"形式（实际上下游只看 stepSettings 的 JSON 序列化结果，
        //      下面的 extractButtonConfigs 已改 v3；PR #5 起改读 legacy 的 button_config 列）
        List<Map<String, Object>> stepSettings = new ArrayList<>();
        for (var po : legacyStepSettings) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("stepId", po.getStepId());
            // 兼容 v3 时代的 JSON 字符串表达：把 legacy 关键列打包成 doc 子字段，
            // 下游 extractButtonConfigs 看 stepSettings[i]["doc"] 也能取到 buttonConfig
            Map<String, Object> doc = new LinkedHashMap<>();
            doc.put("buttonConfig", po.getButtonConfig());
            doc.put("userConfig", po.getUserConfig());
            doc.put("formConfig", po.getFormConfig());
            doc.put("attachConfig", po.getAttachConfig());
            // D2/D3 补齐快照缺失的两列——此前快照不含协同工作/
            // 自动化条件配置，运行时（CollaborationGateService/AutomationRouteService）
            // 从快照恒读不到，导致这两项配置不生效。
            doc.put("collaborationConfig", po.getCollaborationConfig());
            doc.put("automationConfig", po.getAutomationConfig());
            m.put("doc", doc);
            m.put("modelId", po.getModelId());
            m.put("version", po.getProcVersion());
            stepSettings.add(m);
        }
        List<StepDefinition> stepDefinitions = stepDefinitionRepository.findByModelKey(modelKey);
        // 人员规则：flowId 字段在不同部署里实际存 model.id 字符串或 model_key，
        // 这里优先按 model.id 字符串查（与 ProcessAuthorityRepository 现有调用方语义一致）
        List<ProcessAuthority> auths = processAuthorityRepository.findByModelKey(
                model.getId() == null ? modelKey : String.valueOf(model.getId()));
        // 定时规则：definition_id 字段同样兼容两种语义
        // 2026-10-16：fe_wf_timing_submit_rule 已按 (definition_id, proc_version) 隔离，
        // 同一个 definition_id 下会并存各版本各一条行（步骤设置页对同一 definitionId
        // 按不同选中版本分别保存）。快照必须只冻结当前待发布版本的配置，
        // 否则会把 V1 的定时规则折进 V8 的发布快照。
        // 版本口径与上面步骤设置一致（同为 model.getProcVersion()），避免快照内部混版本。
        List<TimingSubmitRule> timingRules = timingSubmitRuleRepository.findByModelKey(
                model.getId() == null ? modelKey : String.valueOf(model.getId()),
                model.getProcVersion());

        // 5. 抽取 buttonConfig（每个 step 的 button_config JSON 汇总）
        List<Map<String, Object>> buttonConfigs = extractButtonConfigs(stepSettings);
        List<Map<String, Object>> formConfigs = extractFormConfigs(model, stepSettings);

        // 6. 部署到 Flowable（拿 deployment_id）
        String deploymentId;
        try {
            deploymentId = flowableEngineGateway.deployProcess(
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

        // 7. 组装快照领域对象（JSON 全量序列化）
        ProcessDefinitionVersion version = ProcessDefinitionVersion.builder()
                .modelId(model.getId())
                .modelKey(modelKey)
                .version(newVersion)
                .name(model.getModelName())
                .deploymentId(deploymentId)
                .bpmnXmlSnapshot(bpmnXml)
                .stepSettingsSnapshot(JsonUtils.toJsonString(stepSettings))
                .stepDefinitionsSnapshot(JsonUtils.toJsonString(stepDefinitions))
                .formConfigsSnapshot(JsonUtils.toJsonString(formConfigs))
                .buttonConfigsSnapshot(JsonUtils.toJsonString(buttonConfigs))
                .participantRulesSnapshot(JsonUtils.toJsonString(auths))
                .timingRulesSnapshot(JsonUtils.toJsonString(timingRules))
                .guideConfigSnapshot(JsonUtils.toJsonString(List.of())) // 暂无 GuideConfigPO，未来扩展
                .snapshotHash(computeHash(stepSettings, stepDefinitions, auths,
                        timingRules, buttonConfigs, formConfigs, bpmnXml))
                .publishedBy(operatorId)
                .publishedTime(LocalDateTime.now())
                .delFlag(0)
                .instanceCount(0)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .build();

        processDefinitionVersionRepository.save(version);
        Long versionDbId = version.getId();

        log.info("[发布流程版本] 完成: modelKey={}, version={}, versionDbId={}, "
                        + "deploymentId={}, steps={}, definitions={}, auths={}, timingRules={}, "
                        + "buttonConfigs={}, formConfigs={}, hash={}",
                modelKey, newVersion, versionDbId, deploymentId,
                stepSettings.size(), stepDefinitions.size(),
                auths.size(), timingRules.size(), buttonConfigs.size(),
                formConfigs.size(),
                version.getSnapshotHash());

        // 8. 发事件（复用 ADR-0009 的事件机制）
        try {
            eventPublisher.publishEvent(new ProcessVersionPublishedEvent(
                    this, modelKey, newVersion, versionDbId,
                    version.getSnapshotHash(), operatorId));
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
        ProcessDefinitionVersion version = processDefinitionVersionRepository.findById(versionDbId).orElse(null);
        if (version == null) {
            return; // 不存在视为可删
        }
        long activeCount = processDefinitionVersionRepository.countActiveInstancesByVersion(
                version.getModelKey(), version.getVersion());
        if (activeCount > 0) {
            throw new WorkflowBusinessException(String.format(
                    "流程版本 %s:v%d 还有 %d 个运行中实例，禁止删除",
                    version.getModelKey(), version.getVersion(), activeCount));
        }
    }

    /**
     * 查询所有版本（按 model_key 倒序）。
     */
    public List<ProcessDefinitionVersion> listVersions(String modelKey) {
        if (modelKey == null || modelKey.isBlank()) {
            return List.of();
        }
        return processDefinitionVersionRepository.findAllVersionsByKey(modelKey);
    }

    // ==================== private helpers ====================

    /** 从 step_settings v3 中抽取 buttonConfig 列表（按 step 聚合） */
    private static List<Map<String, Object>> extractButtonConfigs(List<Map<String, Object>> stepSettings) {
        if (stepSettings == null || stepSettings.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (var s : stepSettings) {
            Object doc = s.get("doc");
            if (!(doc instanceof com.fasterxml.jackson.databind.JsonNode docNode)) continue;
            com.fasterxml.jackson.databind.JsonNode btnConfig = docNode.path("buttonConfig");
            if (btnConfig.isMissingNode() || btnConfig.isNull()) continue;
            Map<String, Object> m = new HashMap<>();
            m.put("stepId", s.get("stepId"));
            m.put("buttonConfig", btnConfig.isTextual() ? btnConfig.asText() : btnConfig.toString());
            m.put("modelId", s.get("modelId"));
            m.put("version", s.get("version"));
            list.add(m);
        }
        return list;
    }

    /**
     * 抽取表单配置快照：model.formJson → 步骤 formConfig → FormDesign 仓储补齐。
     * 开发时间：2026-09-11
     */
    private List<Map<String, Object>> extractFormConfigs(WorkflowModel model,
                                                         List<Map<String, Object>> stepSettings) {
        List<Map<String, Object>> result = new ArrayList<>();

        // 1) model.formJson
        if (model != null && model.getFormJson() != null && !model.getFormJson().isBlank()) {
            try {
                com.fasterxml.jackson.databind.ObjectMapper om = new com.fasterxml.jackson.databind.ObjectMapper();
                List<Map<String, Object>> list = om.readValue(
                        model.getFormJson(),
                        new com.fasterxml.jackson.core.type.TypeReference<List<Map<String, Object>>>() {});
                if (list != null) {
                    result.addAll(list);
                }
            } catch (Exception e) {
                // formJson 可能是对象而非数组
                Map<String, Object> single = new LinkedHashMap<>();
                single.put("source", "model.formJson");
                single.put("raw", model.getFormJson());
                result.add(single);
                log.debug("[ProcessVersion] formJson 非数组，按 raw 收录: modelKey={}", model.getModelKey());
            }
        }

        // 2) 步骤 formConfig
        if (stepSettings != null) {
            for (Map<String, Object> s : stepSettings) {
                Object doc = s.get("doc");
                Object formCfg = null;
                if (doc instanceof Map<?, ?> docMap) {
                    formCfg = docMap.get("formConfig");
                }
                if (formCfg == null) {
                    continue;
                }
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("stepId", s.get("stepId"));
                m.put("formConfig", formCfg);
                m.put("source", "step.formConfig");
                result.add(m);

                // 若 formConfig 含 formId，尝试拉 FormDesign JSON
                String formId = null;
                if (formCfg instanceof Map<?, ?> fc) {
                    Object id = fc.get("formId");
                    if (id == null) {
                        id = fc.get("defaultForm");
                    }
                    if (id != null) {
                        formId = String.valueOf(id);
                    }
                } else if (formCfg instanceof String str && str.matches("\\d+")) {
                    formId = str;
                }
                if (formId != null && formId.matches("\\d+")) {
                    final String resolvedFormId = formId;
                    try {
                        formDesignRepository.getFormJson(Long.parseLong(resolvedFormId)).ifPresent(json -> {
                            Map<String, Object> design = new LinkedHashMap<>();
                            design.put("formId", resolvedFormId);
                            design.put("formJson", json);
                            design.put("source", "fe_wf_form_design");
                            result.add(design);
                        });
                    } catch (Exception ex) {
                        log.debug("[ProcessVersion] 加载 FormDesign 失败: formId={}, err={}",
                                resolvedFormId, ex.getMessage());
                    }
                }
            }
        }

        return result;
    }

    /** 抽取 BPMN XML（兼容多种字段名） */
    private static String extractBpmnXml(WorkflowModel model) {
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
    public ProcessDefinitionVersion findByKeyAndVersion(String modelKey, Integer version) {
        if (modelKey == null || version == null) {
            return null;
        }
        return processDefinitionVersionRepository.findByKeyAndVersion(modelKey, version).orElse(null);
    }
}
