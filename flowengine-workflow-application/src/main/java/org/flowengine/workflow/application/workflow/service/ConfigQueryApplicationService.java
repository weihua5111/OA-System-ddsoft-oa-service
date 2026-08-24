package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.workflow.application.workflow.repo.StepSettingLegacyRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessDefinitionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSettingPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 配置查询应用服务（三级兜底链 - ADR-0010）
 *
 * <p>职责：所有详情页/审批页读 step_settings / form_config / button_config / 人员规则 /
 *      定时规则 / 引导配置的地方，都必须走这个方法，不能直接读 step_setting 表！
 *
 * <p>三级兜底链（按优先级逐级尝试）：
 * <pre>
 *   第 1 优先：inst_info.snapshot_xx（启动那一刻冻结的，最准）
 *   第 2 优先：fe_wf_process_definition.snapshot_xx（版本表快照）
 *   第 3 兜底：fe_wf_step_setting / fe_wf_model 实时查询（兼容老数据 / 调试）
 * </pre>
 *
 * <p>健壮性策略：
 * <ol>
 *   <li>JSON 解析失败 → log warn，返回空 Optional，不抛异常（避免单条坏数据污染详情页）；</li>
 *   <li>所有 getter 接收 null 入参，返回空 Optional 而不是 NPE；</li>
 *   <li>三级都返回空 → 返回空 Optional（让调用方走默认展示逻辑）。</li>
 * </ol>
 *
 * <p>典型用法：
 * <pre>
 *   Optional&lt;Map&lt;String, Object&gt;&gt; stepOpt = configQuery.getStepSetting(instId, stepId);
 *   if (stepOpt.isPresent()) {
 *       Map&lt;String, Object&gt; cfg = stepOpt.get();
 *       // 渲染 cfg 里的字段（buttonConfig / formConfig / userConfig 等）
 *   }
 * </pre>
 *
 * @author FlowEngine
 * @since 2026-07-24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConfigQueryApplicationService {

    private final InstInfoMapper instInfoMapper;
    private final ProcessDefinitionMapper processDefinitionMapper;
    /** PR #4 替代 v3 表：所有 step setting 读改走 legacy 表（fe_wf_step_setting） */
    private final StepSettingLegacyRepository stepSettingLegacyRepository;
    private final WorkflowModelMapper workflowModelMapper;
    private final org.flowengine.workflow.infrastructure.workflow.mapper.ProcessAuthorityMapper processAuthorityMapper;
    private final org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitRuleMapper timingSubmitRuleMapper;
    private final ObjectMapper objectMapper;

    /**
     * 查 step setting（按 instId + stepId）
     *
     * @return 包含 step 配置的 Map；查不到返回 Optional.empty()
     */
    public Optional<Map<String, Object>> getStepSetting(String instId, String stepId) {
        if (instId == null || stepId == null) {
            return Optional.empty();
        }
        Optional<InstInfoPO> instOpt = loadInst(instId);

        // 第 1 优先：实例快照
        Optional<Map<String, Object>> hit = instOpt
                .flatMap(inst -> readJsonArray(inst.getSnapshotStepSettings()))
                .flatMap(list -> findById(list, stepId, "stepId"));
        if (hit.isPresent()) {
            log.debug("[ConfigQuery] getStepSetting 命中实例快照: instId={}, stepId={}", instId, stepId);
            return hit;
        }

        // 第 2 优先：版本表快照
        hit = instOpt
                .map(InstInfoPO::getProcDefinitionDbId)
                .map(processDefinitionMapper::selectById)
                .flatMap(v -> readJsonArray(safeGet(v, ProcessDefinitionPO::getStepSettingsSnapshot)))
                .flatMap(list -> findById(list, stepId, "stepId"));
        if (hit.isPresent()) {
            log.debug("[ConfigQuery] getStepSetting 命中 version 表快照: instId={}, stepId={}", instId, stepId);
            return hit;
        }

        // 第 3 兜底：实时查 fe_wf_step_setting 表（PR #4 替代 v3 表）
        // PR #4: v3 表已 0 行，本兜底改走 legacy 表（fe_wf_step_setting），命中即返回
        Optional<InstInfoPO> instAny = instOpt.isPresent()
                ? instOpt
                : Optional.ofNullable(instInfoMapper.selectByInstId(instId));
        if (instAny.isPresent()) {
            InstInfoPO inst = instAny.get();
            String modelIdStr = inst.getModelid();
            if (modelIdStr != null && !modelIdStr.isBlank()) {
                // legacy 表用 modelId 单维度定位，procVersion 由 step_setting.version 字段区分
                Optional<StepSettingPO> settingOpt = stepSettingLegacyRepository.findLatest(modelIdStr, stepId);
                if (settingOpt.isPresent()) {
                    Map<String, Object> map = poToConfigMap(settingOpt.get());
                    log.info("[ConfigQuery] getStepSetting 命中 legacy 表兜底: instId={}, stepId={}",
                            instId, stepId);
                    return Optional.of(map);
                }
            }
        }
        return Optional.empty();
    }

    /**
     * PR #4: 把 legacy StepSettingPO 转为 ConfigQuery 期望的 Map 形态。
     * <p>仅透出"配置类"字段（opinionName/userConfig/buttonConfig/formConfig 等），
     * 不透出审计字段（createBy/updateBy/updateTime 等），与 v3 doc 子字段语义对齐。
     */
    private Map<String, Object> poToConfigMap(StepSettingPO po) {
        java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("stepId", po.getStepId());
        map.put("modelId", po.getModelId());
        map.put("version", po.getVersion());

        // Tab 1 - 意见框
        putIfPresent(map, "opinionName", po.getOpinionName());
        putIfPresent(map, "opinionTip", po.getOpinionTip());
        putIfPresent(map, "opinionStyle", po.getOpinionStyle());

        // 可见性
        putIfPresent(map, "stepShow", po.getStepShow());
        putIfPresent(map, "stepAttShow", po.getStepAttShow());
        putIfPresent(map, "opinionShow", po.getOpinionShow());

        // 限时
        if (po.getLimitTime() != null) map.put("limitTime", po.getLimitTime());

        // Tab 2 - 按钮配置（PR #4 用 row.buttonConfig 替代 v3 doc.buttonConfig）
        putIfPresent(map, "buttonConfig", po.getButtonConfig());
        // Tab 3 - 用户设置
        putIfPresent(map, "userConfig", po.getUserConfig());
        // Tab 4 - 表单
        putIfPresent(map, "formConfig", po.getFormConfig());
        // Tab 13 - 拼接
        putIfPresent(map, "splicingConfig", po.getSplicingConfig());
        return map;
    }

    private void putIfPresent(Map<String, Object> map, String key, String value) {
        if (value != null && !value.isBlank()) {
            map.put(key, value);
        }
    }

    /**
     * 查 form configs 列表（按 instId）
     */
    public Optional<List<Map<String, Object>>> getFormConfigs(String instId) {
        if (instId == null) return Optional.empty();
        Optional<InstInfoPO> instOpt = loadInst(instId);

        // 第 1 优先：实例快照
        Optional<List<Map<String, Object>>> hit = instOpt
                .flatMap(inst -> readJsonArray(inst.getSnapshotFormConfig()));
        if (hit.isPresent() && !hit.get().isEmpty()) {
            return hit;
        }

        // 第 2 优先：版本表快照
        hit = instOpt
                .map(InstInfoPO::getProcDefinitionDbId)
                .map(processDefinitionMapper::selectById)
                .flatMap(v -> readJsonArray(safeGet(v, ProcessDefinitionPO::getFormConfigsSnapshot)));
        if (hit.isPresent() && !hit.get().isEmpty()) {
            return hit;
        }

        // 第 3 兜底：从 model 表读 formJson
        Optional<InstInfoPO> instAny = instOpt.isPresent()
                ? instOpt
                : Optional.ofNullable(instInfoMapper.selectByInstId(instId));
        if (instAny.isPresent()) {
            InstInfoPO inst = instAny.get();
            String procKey = inst.getProcKey();
            if (procKey != null && !procKey.isBlank()) {
                WorkflowModelPO model = workflowModelMapper.selectByModelKey(procKey);
                if (model != null && model.getFormJson() != null && !model.getFormJson().isBlank()) {
                    try {
                        List<Map<String, Object>> list = objectMapper.readValue(
                                model.getFormJson(), new TypeReference<List<Map<String, Object>>>() {});
                        if (list != null && !list.isEmpty()) {
                            return Optional.of(list);
                        }
                    } catch (Exception e) {
                        log.warn("[ConfigQuery] parseFormJson failed: procKey={}, err={}",
                                procKey, e.getMessage());
                    }
                }
            }
        }
        return Optional.empty();
    }

    /**
     * 查 button configs 列表（按 instId）
     */
    public Optional<List<Map<String, Object>>> getButtonConfigs(String instId) {
        if (instId == null) return Optional.empty();
        Optional<InstInfoPO> instOpt = loadInst(instId);

        Optional<List<Map<String, Object>>> hit = instOpt
                .flatMap(inst -> readJsonArray(inst.getSnapshotButtonConfig()));
        if (hit.isPresent() && !hit.get().isEmpty()) {
            return hit;
        }

        hit = instOpt
                .map(InstInfoPO::getProcDefinitionDbId)
                .map(processDefinitionMapper::selectById)
                .flatMap(v -> readJsonArray(safeGet(v, ProcessDefinitionPO::getButtonConfigsSnapshot)));
        if (hit.isPresent() && !hit.get().isEmpty()) {
            return hit;
        }

        // 实时兜底：从 step_setting.button_config 聚合
        return stepSettingButtonFallback(instId);
    }

    /**
     * 查人员规则（按 instId）
     */
    public Optional<List<Map<String, Object>>> getParticipantRules(String instId) {
        if (instId == null) return Optional.empty();
        Optional<InstInfoPO> instOpt = loadInst(instId);

        Optional<List<Map<String, Object>>> hit = instOpt
                .flatMap(inst -> readJsonArray(inst.getSnapshotParticipantRules()));
        if (hit.isPresent()) {
            return hit;
        }

        hit = instOpt
                .map(InstInfoPO::getProcDefinitionDbId)
                .map(processDefinitionMapper::selectById)
                .flatMap(v -> readJsonArray(safeGet(v, ProcessDefinitionPO::getParticipantRulesSnapshot)));
        if (hit.isPresent()) {
            return hit;
        }

        // 第 3 兜底：实时查 process_authority 表
        String procKey = loadInst(instId).map(InstInfoPO::getProcKey).orElse(null);
        if (procKey != null && !procKey.isBlank()) {
            java.util.List<org.flowengine.workflow.infrastructure.workflow.persistence.ProcessAuthorityPO>
                    live = processAuthorityMapper.selectByModelKey(procKey);
            if (live != null && !live.isEmpty()) {
                java.util.List<Map<String, Object>> maps = new java.util.ArrayList<>();
                for (org.flowengine.workflow.infrastructure.workflow.persistence.ProcessAuthorityPO p : live) {
                    maps.add(objectMapper.convertValue(p,
                            new TypeReference<Map<String, Object>>() {}));
                }
                return Optional.of(maps);
            }
        }
        return Optional.empty();
    }

    /**
     * 查定时规则（按 instId）
     */
    public Optional<List<Map<String, Object>>> getTimingRules(String instId) {
        if (instId == null) return Optional.empty();
        Optional<InstInfoPO> instOpt = loadInst(instId);

        Optional<List<Map<String, Object>>> hit = instOpt
                .flatMap(inst -> readJsonArray(inst.getSnapshotTimingRules()));
        if (hit.isPresent()) {
            return hit;
        }

        hit = instOpt
                .map(InstInfoPO::getProcDefinitionDbId)
                .map(processDefinitionMapper::selectById)
                .flatMap(v -> readJsonArray(safeGet(v, ProcessDefinitionPO::getTimingRulesSnapshot)));
        if (hit.isPresent()) {
            return hit;
        }

        // 第 3 兜底：实时查 timing_submit_rule 表
        String procKey = loadInst(instId).map(InstInfoPO::getProcKey).orElse(null);
        if (procKey != null && !procKey.isBlank()) {
            java.util.List<org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitRulePO>
                    live = timingSubmitRuleMapper.selectByModelKey(procKey);
            if (live != null && !live.isEmpty()) {
                java.util.List<Map<String, Object>> maps = new java.util.ArrayList<>();
                for (org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitRulePO p : live) {
                    maps.add(objectMapper.convertValue(p,
                            new TypeReference<Map<String, Object>>() {}));
                }
                return Optional.of(maps);
            }
        }
        return Optional.empty();
    }

    /**
     * 查引导配置（按 instId）
     */
    public Optional<List<Map<String, Object>>> getGuideConfig(String instId) {
        if (instId == null) return Optional.empty();
        Optional<InstInfoPO> instOpt = loadInst(instId);

        Optional<List<Map<String, Object>>> hit = instOpt
                .flatMap(inst -> readJsonArray(inst.getSnapshotGuideConfig()));
        if (hit.isPresent()) {
            return hit;
        }

        hit = instOpt
                .map(InstInfoPO::getProcDefinitionDbId)
                .map(processDefinitionMapper::selectById)
                .flatMap(v -> readJsonArray(safeGet(v, ProcessDefinitionPO::getGuideConfigSnapshot)));
        if (hit.isPresent()) {
            return hit;
        }

        return Optional.empty();
    }

    /**
     * 查 BPMN XML（按 instId，优先快照）
     */
    public Optional<String> getBpmnXml(String instId) {
        if (instId == null) return Optional.empty();
        Optional<InstInfoPO> instOpt = loadInst(instId);

        // 第 1 优先：实例快照
        Optional<String> hit = instOpt.map(InstInfoPO::getBpmnXmlSnapshot)
                .filter(s -> !s.isBlank());
        if (hit.isPresent()) {
            return hit;
        }

        // 第 2 优先：版本表快照
        hit = instOpt
                .map(InstInfoPO::getProcDefinitionDbId)
                .map(processDefinitionMapper::selectById)
                .map(ProcessDefinitionPO::getBpmnXmlSnapshot)
                .filter(s -> !s.isBlank());
        if (hit.isPresent()) {
            return hit;
        }

        // 第 3 兜底：从 model 表读 bpmnXml
        String procKey = instOpt.map(InstInfoPO::getProcKey).orElse(null);
        if (procKey != null && !procKey.isBlank()) {
            WorkflowModelPO model = workflowModelMapper.selectByModelKey(procKey);
            if (model != null && model.getBpmnXml() != null && !model.getBpmnXml().isBlank()) {
                return Optional.of(model.getBpmnXml());
            }
        }
        return Optional.empty();
    }

    // ==================== private helpers ====================

    private Optional<InstInfoPO> loadInst(String instId) {
        if (instId == null) return Optional.empty();
        return Optional.ofNullable(instInfoMapper.selectByInstId(instId));
    }

    /**
     * 把 JSON 字符串解析为 List&lt;Map&lt;String, Object&gt;&gt;。
     * <p>用于读取快照字段（stepSettings / formConfigs / buttonConfigs / participantRules /
     * timingRules / guideConfig）。所有快照字段统一存储为这种形态。</p>
     */
    private Optional<List<Map<String, Object>>> readJsonArray(String json) {
        if (json == null || json.isBlank()) return Optional.empty();
        try {
            List<Map<String, Object>> list = objectMapper.readValue(
                    json, new TypeReference<List<Map<String, Object>>>() {});
            return Optional.ofNullable(list);
        } catch (Exception e) {
            log.warn("[ConfigQuery] parseJsonArray failed: err={}", e.getMessage());
            return Optional.empty();
        }
    }

    private Optional<Map<String, Object>> findById(
            List<Map<String, Object>> list, String id, String idField) {
        if (list == null || id == null || idField == null) return Optional.empty();
        return list.stream()
                .filter(m -> m != null && id.equals(String.valueOf(m.get(idField))))
                .findFirst();
    }

    private static <T> String safeGet(T obj, java.util.function.Function<T, String> getter) {
        if (obj == null) return null;
        try {
            return getter.apply(obj);
        } catch (Exception e) {
            return null;
        }
    }

    private Optional<List<Map<String, Object>>> stepSettingButtonFallback(String instId) {
        // PR #4: v3 表已 0 行，改走 legacy 表（fe_wf_step_setting）
        InstInfoPO inst = loadInst(instId).orElse(null);
        if (inst == null) return Optional.empty();
        String modelIdStr = inst.getModelid();
        if (modelIdStr == null || modelIdStr.isBlank()) return Optional.empty();

        java.util.List<StepSettingPO> settings = stepSettingLegacyRepository.listActive(modelIdStr);
        if (settings == null || settings.isEmpty()) return Optional.empty();
        java.util.List<Map<String, Object>> list = new java.util.ArrayList<>();
        for (var s : settings) {
            String buttonConfig = s.getButtonConfig();
            if (buttonConfig != null && !buttonConfig.isBlank()) {
                Map<String, Object> m = new java.util.HashMap<>();
                m.put("stepId", s.getStepId());
                m.put("buttonConfig", buttonConfig);
                m.put("modelId", String.valueOf(s.getModelId()));
                list.add(m);
            }
        }
        return list.isEmpty() ? Optional.empty() : Optional.of(list);
    }
}
