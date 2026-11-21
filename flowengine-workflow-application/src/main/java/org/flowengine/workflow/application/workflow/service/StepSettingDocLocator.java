package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.stereotype.Service;

/**
 * 20261121-chenweihua：步骤级配置列（collaboration_config / automation_config 等）
 * 的运行时统一定位器，供 {@link CollaborationGateService}（D3 会签）与
 * {@link AutomationRouteService}（D2 自动化条件）复用。
 *
 * <p>读取优先级：
 * <ol>
 *   <li>inst_info.snapshot_step_settings 启动快照 —— 流程运行中改配置不影响在途实例。
 *       兼容三种落库格式：
 *       <ul>
 *         <li>数组 [{stepId, doc}]（ProcessVersionApplicationService.publish /
 *             ProcessInstanceSnapshotService.serializeStepSettings 写入，主流格式）；</li>
 *         <li>单对象 {stepId, doc}（旧版单步骤快照）；</li>
 *         <li>平铺 map {stepId: doc}（历史兼容格式）。</li>
 *       </ul>
 *       此前 CollaborationGateService 只按平铺 map 读（root.get(stepId)），
 *       对主流数组格式恒取不到 → 会签配置永远落默认值，本类统一修复。</li>
 *   <li>快照缺失（老实例）或快照缺该列（旧快照写入时未包含）→ 回退 legacy 表
 *       fe_step_setting（按 model_id + proc_version + step_id 精确定位，
 *       与 SubmitPostProcessService.selectStepSetting 同口径）。</li>
 * </ol>
 *
 * <p>任何读取/解析失败都返回 null（调用方自行落默认值），绝不阻断提交主链路。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepSettingDocLocator {

    private final InstInfoMapper instInfoMapper;
    private final StepSettingRepository stepSettingLegacyRepository;
    private final ObjectMapper objectMapper;

    /**
     * 读取指定步骤的某个配置列，返回其 JSON 字符串原文（可能为 null）。
     *
     * @param instId 流程实例ID（businessKey）
     * @param stepId BPMN 步骤ID
     * @param field  配置列名，如 "collaborationConfig" / "automationConfig"
     * @return 配置 JSON 字符串；无配置或读取失败返回 null
     */
    public String getConfigJson(String instId, String stepId, String field) {
        if (instId == null || stepId == null || field == null) {
            return null;
        }
        try {
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo == null) {
                return null;
            }
            // 1) 启动快照优先
            String fromSnapshot = readFromSnapshot(instInfo.getSnapshotStepSettings(), stepId, field);
            if (fromSnapshot != null && !fromSnapshot.isBlank()) {
                return fromSnapshot;
            }
            // 2) 回退 legacy 表（老实例无快照 / 旧快照缺该列）
            // 20261122-chenweihua：老实例 proc_definition_db_id 可能为空（仅 modelid 有值，
            // 实测实例 1e389928 即如此），此时改用 modelid 定位 legacy 表，
            // 否则回退恒 miss → 会签/自动化配置落默认值，步骤配置对老实例不生效。
            String modelId = instInfo.getProcDefinitionDbId() != null
                    ? String.valueOf(instInfo.getProcDefinitionDbId())
                    : instInfo.getModelid();
            if (modelId == null || modelId.isBlank() || instInfo.getProcVersion() == null) {
                return null;
            }
            return stepSettingLegacyRepository
                    .findOne(modelId, instInfo.getProcVersion(), stepId)
                    .map(po -> legacyField(po, field))
                    .orElse(null);
        } catch (Exception e) {
            log.warn("[步骤配置定位] 读取失败: instId={}, stepId={}, field={}, err={}",
                    instId, stepId, field, e.getMessage());
            return null;
        }
    }

    /** 从快照 JSON 中定位 stepId 对应的 doc 节点并取出 field 列（兼容数组/单对象/平铺 map） */
    private String readFromSnapshot(String snapshotJson, String stepId, String field) throws Exception {
        if (snapshotJson == null || snapshotJson.isBlank()) {
            return null;
        }
        JsonNode root = objectMapper.readTree(snapshotJson);
        JsonNode doc = null;
        if (root.isArray()) {
            // 主流格式：[{stepId, doc}, ...]
            for (JsonNode item : root) {
                if (stepId.equals(item.path("stepId").asText())) {
                    doc = item.path("doc");
                    break;
                }
            }
        } else if (root.isObject()) {
            if (root.has("stepId") && root.has("doc")) {
                // 旧版单对象格式：{stepId, doc}
                if (stepId.equals(root.path("stepId").asText())) {
                    doc = root.path("doc");
                }
            } else {
                // 历史平铺 map 格式：{stepId: doc}
                doc = root.get(stepId);
            }
        }
        if (doc == null || !doc.hasNonNull(field)) {
            return null;
        }
        JsonNode value = doc.get(field);
        // 列值通常是 JSON 字符串（text 节点）；兼容直接存对象/数组的写法
        return value.isTextual() ? value.asText() : value.toString();
    }

    /** legacy 表 PO 取对应配置列（仅暴露运行时需要的两列，其余列不在此收口） */
    private static String legacyField(StepSetting po, String field) {
        switch (field) {
            case "collaborationConfig": return po.getCollaborationConfig();
            case "automationConfig": return po.getAutomationConfig();
            default: return null;
        }
    }
}