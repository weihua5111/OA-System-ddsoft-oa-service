package org.flowengine.workflow.application.workflow.service.stepsetting;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.StepSettingDiffResponse;
import org.flowengine.workflow.application.workflow.dto.StepSettingDiffResponse.FieldPatch;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 步骤配置 diff 服务 —— PR #2。
 *
 * <p>职责：
 * <ul>
 *   <li>读服务端当前 step 配置 → serverJson</li>
 *   <li>前端传 clientJson（自己保存时的最后已知状态，JSON 字符串）</li>
 *   <li>逐字段比对，差异字段进 patches（不递归整棵 JSON 树，只比顶层字段）</li>
 * </ul>
 *
 * <p>为什么不递归：JSON 列本身可能是任意结构（userConfig.sponsorList 等），深度递归会让前端
 * 难以做"字段级合并"。本服务只输出顶层字段差异，前端按 {@code path} 做粒度可控的合并 UI。
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepSettingDiffService {

    private final StepSettingRepository repository;
    private final ObjectMapper objectMapper;
    private final StepSettingEtagCalculator etagCalculator;

    /**
     * 计算字段级 diff。
     *
     * @param modelId      流程模型 ID
     * @param stepId       BPMN 节点 ID
     * @param clientEtag   客户端传来的 etag（仅展示用，不参与比对）
     * @param clientJson   客户端"上次已知"的服务端状态（JSON 字符串，前端拿自己 save 前的最后一次 GET 响应）
     * @return diff 响应；step 未配置 → 抛 STEP_SETTING_NOT_FOUND
     */
    public StepSettingDiffResponse diff(String modelId, String stepId, String clientEtag, String clientJson) {
        return diff(modelId, null, stepId, clientEtag, clientJson);
    }

    /**
     * 计算字段级 diff（按版本）。
     *
     * <p>20261016-chenweihua：原实现只接 (modelId, stepId)，内部 {@code findLatest} 取的是
     * 「该 step 任意版本里 proc_version 最大或 version 最新」的那条——
     * 编辑器正在编辑 V1 时，diff 却拿 V8 的行来比，用户看到的「服务端已变」完全是另一个版本的字段。
     * 前端据此做三选一合并，等于把 V8 的值合并进 V1。</p>
     *
     * @param procVersion 业务版本号；为空时退回旧的 findLatest 行为（兼容旧调用方）
     */
    public StepSettingDiffResponse diff(String modelId, Integer procVersion, String stepId,
                                        String clientEtag, String clientJson) {
        Optional<StepSetting> poOpt = procVersion == null
                ? repository.findLatest(modelId, stepId)
                : repository.findOne(modelId, procVersion, stepId);
        if (poOpt.isEmpty()) {
            throw WorkflowBusinessException.stepSettingNotFound(modelId, stepId);
        }
        StepSetting server = poOpt.get();
        String serverEtag = etagCalculator.compute(server);

        JsonNode serverNode = poToJsonNode(server);
        JsonNode clientNode = parseClient(clientJson);

        List<FieldPatch> patches = new ArrayList<>();
        // 字段集合取并集（防止 client 比 server 多了字段）
        java.util.Set<String> paths = new java.util.LinkedHashSet<>();
        serverNode.fieldNames().forEachRemaining(paths::add);
        if (clientNode.isObject()) {
            clientNode.fieldNames().forEachRemaining(paths::add);
        }
        for (String path : paths) {
            JsonNode s = serverNode.get(path);
            JsonNode c = clientNode.get(path);
            if (!java.util.Objects.equals(s, c)) {
                patches.add(new FieldPatch("/" + path, c, s));
            }
        }
        log.info("[StepSettingDiff] modelId={}, stepId={}, clientEtag={}, serverEtag={}, diffFields={}",
                modelId, stepId, clientEtag, serverEtag, patches.size());
        return new StepSettingDiffResponse(serverEtag, clientEtag, patches);
    }

    /**
     * PO → 浅 JSON Node（仅顶层字段）。{@code id} / {@code createBy} / {@code createTime} 不参与比对（这些是审计元数据）。
     */
    private JsonNode poToJsonNode(StepSetting po) {
        var node = objectMapper.createObjectNode();
        putIfNotNull(node, "stepId", po.getStepId());
        putIfNotNull(node, "version", po.getVersion());

        // Tab 1 - 意见框
        putIfNotNull(node, "opinionName", po.getOpinionName());
        putIfNotNull(node, "opinionTip", po.getOpinionTip());
        putIfNotNull(node, "opinionStyle", po.getOpinionStyle());

        // Tab 1 - 基本选项
        putIfNotNull(node, "firstStep", po.getFirstStep());
        putIfNotNull(node, "showQuick", po.getShowQuick());
        putIfNotNull(node, "showAgree", po.getShowAgree());
        putIfNotNull(node, "showEvaluate", po.getShowEvaluate());
        putIfNotNull(node, "enableNotice", po.getEnableNotice());
        putIfNotNull(node, "showCustomLabel", po.getShowCustomLabel());
        putIfNotNull(node, "showProcessStepChart", po.getShowProcessStepChart());
        putIfNotNull(node, "showPublicAtt", po.getShowPublicAtt());
        putIfNotNull(node, "showOpinionEdit", po.getShowOpinionEdit());
        putIfNotNull(node, "backupOpinionAbled", po.getBackupOpinionAbled());
        putIfNotNull(node, "showRelatedData", po.getShowRelatedData());
        putIfNotNull(node, "showAutographPhoto", po.getShowAutographPhoto());
        putIfNotNull(node, "showStartTime", po.getShowStartTime());
        putIfNotNull(node, "showConsumeTime", po.getShowConsumeTime());
        putIfNotNull(node, "showEditDelOption", po.getShowEditDelOption());
        putIfNotNull(node, "opinionPosition", po.getOpinionPosition());
        putIfNotNull(node, "userSelectInDetail", po.getUserSelectInDetail());
        putIfNotNull(node, "requiredOption", po.getRequiredOption());
        putIfNotNull(node, "requiredOpinion", po.getRequiredOpinion());
        putIfNotNull(node, "agreeRequired", po.getAgreeRequired());
        putIfNotNull(node, "disagreeRequired", po.getDisagreeRequired());
        putIfNotNull(node, "menuTypeId", po.getMenuTypeId());

        // Tab 1 - PC 样式
        putIfNotNull(node, "pcStepPosition", po.getPcStepPosition());
        putIfNotNull(node, "pcStepStyle", po.getPcStepStyle());

        // Tab 1 - 可见性
        putIfNotNull(node, "stepShow", po.getStepShow());
        putIfNotNull(node, "stepAttShow", po.getStepAttShow());
        putIfNotNull(node, "opinionShow", po.getOpinionShow());

        // Tab 1 - 限时
        putIfNotNull(node, "limitTime", po.getLimitTime());
        putIfNotNull(node, "limitTimeCalMode", po.getLimitTimeCalMode());
        putIfNotNull(node, "reminderTime", po.getReminderTime());
        putIfNotNull(node, "reminderNumber", po.getReminderNumber());
        putIfNotNull(node, "reminderInterval", po.getReminderInterval());
        putIfNotNull(node, "weekDayExclude", po.getWeekDayExclude());
        putIfNotNull(node, "noticeExpression", po.getNoticeExpression());
        putIfNotNull(node, "timeoutNoticeExpression", po.getTimeoutNoticeExpression());

        // Tab 1 - 图标
        putIfNotNull(node, "iconType", po.getIconType());
        putIfNotNull(node, "iconImgurl", po.getIconImgurl());
        putIfNotNull(node, "iconImgurl2", po.getIconImgurl2());
        putIfNotNull(node, "iconImgurl3", po.getIconImgurl3());

        // Tab 4 - 表单
        putIfNotNull(node, "defaultForm", po.getDefaultForm());
        putIfNotNull(node, "defaultVersion", po.getDefaultVersion());

        // JSON 列：原样字符串塞进 JSON 字符串（前端解析后比对即可）
        putIfNotNull(node, "showStepList", po.getShowStepList());
        putIfNotNull(node, "showAttStepList", po.getShowAttStepList());
        putIfNotNull(node, "showOpinionStepList", po.getShowOpinionStepList());
        putIfNotNull(node, "assignStepUserModel", po.getAssignStepUserModel());
        putIfNotNull(node, "assignUserList", po.getAssignUserList());
        putIfNotNull(node, "autoUserList", po.getAutoUserList());
        putIfNotNull(node, "timeoutFeedbackUserList", po.getTimeoutFeedbackUserList());
        putIfNotNull(node, "efficiencyConfig", po.getEfficiencyConfig());
        putIfNotNull(node, "publicAttAuthority", po.getPublicAttAuthority());
        putIfNotNull(node, "buttonConfig", po.getButtonConfig());
        putIfNotNull(node, "userConfig", po.getUserConfig());
        putIfNotNull(node, "formConfig", po.getFormConfig());
        putIfNotNull(node, "automationConfig", po.getAutomationConfig());
        putIfNotNull(node, "attachConfig", po.getAttachConfig());
        putIfNotNull(node, "collaborationConfig", po.getCollaborationConfig());
        putIfNotNull(node, "storageConfig", po.getStorageConfig());
        putIfNotNull(node, "dataOperationConfig", po.getDataOperationConfig());
        putIfNotNull(node, "ledgerConfig", po.getLedgerConfig());
        putIfNotNull(node, "operationConfig", po.getOperationConfig());
        putIfNotNull(node, "kanbanConfig", po.getKanbanConfig());
        putIfNotNull(node, "splicingConfig", po.getSplicingConfig());
        // 2026-10-16：新增 start_event_config（开始事件的 conditionSubmit/eventSubmit/apiSubmit）。
        // 本方法是逐字段枚举的，新增列若不同步登记，乐观锁冲突时的 /diff 字段级合并就会漏掉这块配置。
        putIfNotNull(node, "startEventConfig", po.getStartEventConfig());

        return node;
    }

    private void putIfNotNull(com.fasterxml.jackson.databind.node.ObjectNode node, String field, Object value) {
        if (value != null) {
            node.putPOJO(field, value);
        }
    }

    /**
     * 解析前端传来的 clientJson；空 / null / 非法 → 空 ObjectNode（视作"客户端什么都没看过"）。
     */
    private JsonNode parseClient(String clientJson) {
        if (clientJson == null || clientJson.isBlank()) {
            return objectMapper.createObjectNode();
        }
        try {
            JsonNode n = objectMapper.readTree(clientJson);
            return n.isObject() ? n : objectMapper.createObjectNode();
        } catch (Exception e) {
            log.warn("[StepSettingDiff] clientJson 解析失败，视为空对象: {}", e.getMessage());
            return objectMapper.createObjectNode();
        }
    }
}