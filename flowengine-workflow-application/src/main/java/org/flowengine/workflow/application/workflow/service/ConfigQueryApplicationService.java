package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.domain.model.definition.ProcessAuthority;
import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;
import org.flowengine.workflow.domain.model.definition.TimingSubmitRule;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.ProcessAuthorityRepository;
import org.flowengine.workflow.domain.repository.ProcessDefinitionVersionRepository;
import org.flowengine.workflow.domain.repository.TimingSubmitRuleRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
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

    private final InstInfoRepository instInfoRepository;
    private final ProcessDefinitionVersionRepository processDefinitionVersionRepository;
    /** PR #4 替代 v3 表：所有 step setting 读改走 legacy 表（fe_wf_step_setting） */
    private final StepSettingRepository stepSettingLegacyRepository;
    private final WorkflowModelRepository workflowModelRepository;
    private final ProcessAuthorityRepository processAuthorityRepository;
    private final TimingSubmitRuleRepository timingSubmitRuleRepository;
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
        Optional<InstInfo> instOpt = loadInst(instId);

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
                .map(InstInfo::getProcDefinitionDbId)
                .flatMap(processDefinitionVersionRepository::findById)
                .flatMap(v -> readJsonArray(safeGet(v, ProcessDefinitionVersion::getStepSettingsSnapshot)))
                .flatMap(list -> findById(list, stepId, "stepId"));
        if (hit.isPresent()) {
            log.debug("[ConfigQuery] getStepSetting 命中 version 表快照: instId={}, stepId={}", instId, stepId);
            return hit;
        }

        // 第 3 兜底：实时查 fe_wf_step_setting 表（PR #4 替代 v3 表）
        // PR #4: v3 表已 0 行，本兜底改走 legacy 表（fe_wf_step_setting），命中即返回
        Optional<InstInfo> instAny = instOpt.isPresent()
                ? instOpt
                : loadInst(instId);
        if (instAny.isPresent()) {
            InstInfo inst = instAny.get();
            String modelIdStr = inst.getModelid();
            if (modelIdStr != null && !modelIdStr.isBlank()) {
                // legacy 表用 modelId 单维度定位，procVersion 由 step_setting.version 字段区分
                Optional<StepSetting> settingOpt = stepSettingLegacyRepository.findLatest(modelIdStr, stepId);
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
     * PR #4: 把 legacy StepSetting 转为 ConfigQuery 期望的 Map 形态。
     * <p>仅透出"配置类"字段（opinionName/userConfig/buttonConfig/formConfig 等），
     * 不透出审计字段（createBy/updateBy/updateTime 等），与 v3 doc 子字段语义对齐。
     */
    private Map<String, Object> poToConfigMap(StepSetting po) {
        Map<String, Object> map = new LinkedHashMap<>();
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
        Optional<InstInfo> instOpt = loadInst(instId);

        // 第 1 优先：实例快照
        Optional<List<Map<String, Object>>> hit = instOpt
                .flatMap(inst -> readJsonArray(inst.getSnapshotFormConfig()));
        if (hit.isPresent() && !hit.get().isEmpty()) {
            return hit;
        }

        // 第 2 优先：版本表快照
        hit = instOpt
                .map(InstInfo::getProcDefinitionDbId)
                .flatMap(processDefinitionVersionRepository::findById)
                .flatMap(v -> readJsonArray(safeGet(v, ProcessDefinitionVersion::getFormConfigsSnapshot)));
        if (hit.isPresent() && !hit.get().isEmpty()) {
            return hit;
        }

        // 第 3 兜底：从 model 表读 formJson
        Optional<InstInfo> instAny = instOpt.isPresent()
                ? instOpt
                : loadInst(instId);
        if (instAny.isPresent()) {
            InstInfo inst = instAny.get();
            String procKey = inst.getProcKey();
            if (procKey != null && !procKey.isBlank()) {
                WorkflowModel model = workflowModelRepository.findByModelKey(procKey).orElse(null);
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
        Optional<InstInfo> instOpt = loadInst(instId);

        Optional<List<Map<String, Object>>> hit = instOpt
                .flatMap(inst -> readJsonArray(inst.getSnapshotButtonConfig()));
        if (hit.isPresent() && !hit.get().isEmpty()) {
            return hit;
        }

        hit = instOpt
                .map(InstInfo::getProcDefinitionDbId)
                .flatMap(processDefinitionVersionRepository::findById)
                .flatMap(v -> readJsonArray(safeGet(v, ProcessDefinitionVersion::getButtonConfigsSnapshot)));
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
        Optional<InstInfo> instOpt = loadInst(instId);

        Optional<List<Map<String, Object>>> hit = instOpt
                .flatMap(inst -> readJsonArray(inst.getSnapshotParticipantRules()));
        if (hit.isPresent()) {
            return hit;
        }

        hit = instOpt
                .map(InstInfo::getProcDefinitionDbId)
                .flatMap(processDefinitionVersionRepository::findById)
                .flatMap(v -> readJsonArray(safeGet(v, ProcessDefinitionVersion::getParticipantRulesSnapshot)));
        if (hit.isPresent()) {
            return hit;
        }

        // 第 3 兜底：实时查 process_authority 表
        String procKey = loadInst(instId).map(InstInfo::getProcKey).orElse(null);
        if (procKey != null && !procKey.isBlank()) {
            List<ProcessAuthority> live = processAuthorityRepository.findByModelKey(procKey);
            if (!live.isEmpty()) {
                List<Map<String, Object>> maps = new ArrayList<>();
                for (ProcessAuthority p : live) {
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
        Optional<InstInfo> instOpt = loadInst(instId);

        Optional<List<Map<String, Object>>> hit = instOpt
                .flatMap(inst -> readJsonArray(inst.getSnapshotTimingRules()));
        if (hit.isPresent()) {
            return hit;
        }

        hit = instOpt
                .map(InstInfo::getProcDefinitionDbId)
                .flatMap(processDefinitionVersionRepository::findById)
                .flatMap(v -> readJsonArray(safeGet(v, ProcessDefinitionVersion::getTimingRulesSnapshot)));
        if (hit.isPresent()) {
            return hit;
        }

        // 第 3 兜底：实时查 timing_submit_rule 表
        // 2026-10-16：fe_wf_timing_submit_rule 已按 (definition_id, proc_version) 隔离，
        // 同一个 definition_id 下并存各版本各一条行。这里必须按"实例自身的版本"取，
        // 否则运行中的 V8 实例会读到 V1 的定时规则（跨版本配置串用）。
        // 版本解析不出来时返回空而不是退回全版本查询 —— 宁可没规则，也不能给错版本。
        if (instOpt.isPresent()) {
            InstInfo inst = instOpt.get();
            String procKey = inst.getProcKey();
            Integer procVersion = resolveInstanceProcVersion(inst);
            if (procKey != null && !procKey.isBlank() && procVersion != null) {
                // definition_id 列实际存的是 fe_wf_model.id 的字符串形式，不是 model_key
                // （现网 fe_wf_timing_submit_rule 全表 3 行均为雪花 id）。
                // 直接拿 procKey 去匹配永远查不到，故先解析成 model.id 再查；
                // model 解析不到时退回 procKey，兼容历史上按 model_key 存储的部署。
                String definitionId = workflowModelRepository.findByModelKey(procKey)
                        .map(m -> m.getId() == null ? procKey : String.valueOf(m.getId()))
                        .orElse(procKey);
                List<TimingSubmitRule> live =
                        timingSubmitRuleRepository.findByModelKey(definitionId, procVersion);
                if (!live.isEmpty()) {
                    List<Map<String, Object>> maps = new ArrayList<>();
                    for (TimingSubmitRule p : live) {
                        maps.add(objectMapper.convertValue(p,
                                new TypeReference<Map<String, Object>>() {}));
                    }
                    return Optional.of(maps);
                }
            }
        }
        return Optional.empty();
    }

    /**
     * 从实例的 procId 解析流程版本号。
     * <p>instInfo.proc_id 形如 {@code model_xxx:8:15004}（modelKey:version:deployId），
     * 与 ProcessInstanceConfigService.resolveInstanceProcVersion 同一口径。
     *
     * @return 版本号；解析不出或小于 1 时返回 null
     */
    private Integer resolveInstanceProcVersion(InstInfo instInfo) {
        String procId = instInfo == null ? null : instInfo.getProcId();
        if (procId == null || procId.isBlank()) {
            return null;
        }
        String[] parts = procId.split(":");
        if (parts.length < 2) {
            return null;
        }
        try {
            int version = Integer.parseInt(parts[1].trim());
            return version >= 1 ? version : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 查引导配置（按 instId）
     */
    public Optional<List<Map<String, Object>>> getGuideConfig(String instId) {
        if (instId == null) return Optional.empty();
        Optional<InstInfo> instOpt = loadInst(instId);

        Optional<List<Map<String, Object>>> hit = instOpt
                .flatMap(inst -> readJsonArray(inst.getSnapshotGuideConfig()));
        if (hit.isPresent()) {
            return hit;
        }

        hit = instOpt
                .map(InstInfo::getProcDefinitionDbId)
                .flatMap(processDefinitionVersionRepository::findById)
                .flatMap(v -> readJsonArray(safeGet(v, ProcessDefinitionVersion::getGuideConfigSnapshot)));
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
        Optional<InstInfo> instOpt = loadInst(instId);

        // 第 1 优先：实例快照
        Optional<String> hit = instOpt.map(InstInfo::getBpmnXmlSnapshot)
                .filter(s -> !s.isBlank());
        if (hit.isPresent()) {
            return hit;
        }

        // 第 2 优先：版本表快照
        hit = instOpt
                .map(InstInfo::getProcDefinitionDbId)
                .flatMap(processDefinitionVersionRepository::findById)
                .map(ProcessDefinitionVersion::getBpmnXmlSnapshot)
                .filter(s -> !s.isBlank());
        if (hit.isPresent()) {
            return hit;
        }

        // 第 3 兜底：从 model 表读 bpmnXml
        String procKey = instOpt.map(InstInfo::getProcKey).orElse(null);
        if (procKey != null && !procKey.isBlank()) {
            WorkflowModel model = workflowModelRepository.findByModelKey(procKey).orElse(null);
            if (model != null && model.getBpmnXml() != null && !model.getBpmnXml().isBlank()) {
                return Optional.of(model.getBpmnXml());
            }
        }
        return Optional.empty();
    }

    // ==================== private helpers ====================

    private Optional<InstInfo> loadInst(String instId) {
        if (instId == null) return Optional.empty();
        return instInfoRepository.findByInstId(instId);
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
        InstInfo inst = loadInst(instId).orElse(null);
        if (inst == null) return Optional.empty();
        String modelIdStr = inst.getModelid();
        if (modelIdStr == null || modelIdStr.isBlank()) return Optional.empty();

        List<StepSetting> settings = stepSettingLegacyRepository.listActive(modelIdStr);
        if (settings == null || settings.isEmpty()) return Optional.empty();
        List<Map<String, Object>> list = new ArrayList<>();
        for (var s : settings) {
            String buttonConfig = s.getButtonConfig();
            if (buttonConfig != null && !buttonConfig.isBlank()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("stepId", s.getStepId());
                m.put("buttonConfig", buttonConfig);
                m.put("modelId", String.valueOf(s.getModelId()));
                list.add(m);
            }
        }
        return list.isEmpty() ? Optional.empty() : Optional.of(list);
    }
}
