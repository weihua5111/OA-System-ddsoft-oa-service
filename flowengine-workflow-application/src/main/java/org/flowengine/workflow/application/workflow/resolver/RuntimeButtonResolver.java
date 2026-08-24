package org.flowengine.workflow.application.workflow.resolver;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.repo.StepSettingLegacyRepository;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSettingPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * 运行时按钮解析器（PR #R8）—— 把 {@code fe_wf_step_setting_legacy.button_config}（JSON 字符串）解析为
 * 当前步骤实际可显示的按钮列表。
 *
 * <h3>设计动机</h3>
 * <p>步骤设置中 Tab 2（按钮配置）保存的是结构化 JSON（assignButton[] 字段，见
 * {@code operationConfig/index.vue} 的 {@code assignButton} 模型），但运行时待办页需要：
 * <ul>
 *   <li>按"待办详情显示"（{@code detailShow}）过滤</li>
 *   <li>按"事件类型"（{@code event}）映射为按钮类型（办理/加签/委托/收回/查看/启动业务等）</li>
 *   <li>解析 {@code userList}（运行时用户）作为按钮的可见权限</li>
 *   <li>解析 {@code value} / {@code flowName} / {@code flowParams}（启动业务）以供按钮点击触发</li>
 * </ul>
 *
 * <h3>注意</h3>
 * <p>本类只读 step_setting 表的 JSON 配置，不影响旧的 {@code StepOperationConfigApplicationService}
 * （后者维护独立的 {@code fe_wf_step_operation_config} 表）。两条链路并存，
 * 但前者面向"新版 step_setting 设计器"，后者面向"旧版按钮配置"，互不干扰。
 *
 * <h3>健壮性</h3>
 * <ul>
 *   <li>JSON 解析失败 → 返回空列表（不让单步配置错误导致待办页 500）</li>
 *   <li>step 配置不存在 → 返回空列表</li>
 *   <li>字段缺失 → 用空字符串/null 兜底</li>
 *   <li>本类不修改任何状态，全部为只读</li>
 * </ul>
 *
 * <p>【20260806-P1-fix #R8】本类的存在是为了让"按钮配置"100% 落库后被运行时正确解释。
 * <p>作者：陈伟华
 * @since 2026-08-06
 */
@Component
@RequiredArgsConstructor
public class RuntimeButtonResolver {

    private static final Logger log = LoggerFactory.getLogger(RuntimeButtonResolver.class);

    private final StepSettingLegacyRepository stepSettingRepository;
    private final ObjectMapper objectMapper;

    /**
     * 解析当前步骤应该显示的按钮集合。
     *
     * @param modelId     流程定义 modelId
     * @param procVersion 流程版本号
     * @param stepId      BPMN 节点 ID（当前所在步骤）
     * @return 按钮列表（detailShow=true 的项），按 JSON 中原始顺序；空列表表示无可用按钮
     */
    public List<ResolvedButton> resolveButtons(String modelId, Integer procVersion, String stepId) {
        if (modelId == null || modelId.isBlank() || stepId == null || stepId.isBlank()) {
            log.debug("[RuntimeButtonResolver] 参数缺失: modelId={}, procVersion={}, stepId={}",
                    modelId, procVersion, stepId);
            return Collections.emptyList();
        }
        Integer ver = procVersion != null && procVersion >= 1 ? procVersion : 1;
        var poOpt = stepSettingRepository.findOne(modelId, ver, stepId);
        if (poOpt.isEmpty()) {
            log.debug("[RuntimeButtonResolver] step_setting 不存在: modelId={}, procVersion={}, stepId={}",
                    modelId, ver, stepId);
            return Collections.emptyList();
        }
        StepSettingPO po = poOpt.get();
        String buttonJson = po.getButtonConfig();
        if (buttonJson == null || buttonJson.isBlank()) {
            return Collections.emptyList();
        }
        return parseButtons(buttonJson);
    }

    /**
     * JSON 字符串 → 按钮列表（私有，便于单测覆盖）。
     *
     * @param buttonJson {@code fe_wf_step_setting_legacy.button_config} 的 JSON 字符串
     * @return 解析后的按钮列表（已按 detailShow 过滤）
     */
    List<ResolvedButton> parseButtons(String buttonJson) {
        JsonNode root;
        try {
            root = objectMapper.readTree(buttonJson);
        } catch (Exception ex) {
            // 配置异常 → 不让待办页崩，记录警告并返回空列表
            log.warn("[RuntimeButtonResolver] button_config JSON 解析失败，按钮将不显示: {}", ex.getMessage());
            return Collections.emptyList();
        }
        // 兼容 2 种 JSON 形态：
        //   1) [{detailShow, button, event, ...}, ...]  ← 旧 operationConfig 风格
        //   2) {assignButton: [...], startFlowButton: [...]}  ← 未来可能的拆分结构
        JsonNode arrNode = root;
        if (root.isObject() && root.has("assignButton")) {
            arrNode = root.get("assignButton");
        }
        if (arrNode == null || !arrNode.isArray()) {
            return Collections.emptyList();
        }
        List<ResolvedButton> result = new ArrayList<>(arrNode.size());
        Iterator<JsonNode> it = arrNode.elements();
        int idx = 0;
        while (it.hasNext()) {
            JsonNode node = it.next();
            ResolvedButton btn = toButton(node, idx++);
            if (btn != null) {
                result.add(btn);
            }
        }
        return result;
    }

    private ResolvedButton toButton(JsonNode node, int idx) {
        if (node == null || !node.isObject()) return null;
        Boolean detailShow = node.has("detailShow") && node.get("detailShow").asBoolean(false);
        if (!Boolean.TRUE.equals(detailShow)) {
            // 未勾选"待办详情显示" → 不展示
            return null;
        }
        ResolvedButton btn = new ResolvedButton();
        btn.setSort(idx);
        btn.setKey("btn_" + idx);
        btn.setLabel(textOrEmpty(node, "button"));
        btn.setEvent(textOrEmpty(node, "event"));
        btn.setType(mapEventToType(textOrEmpty(node, "event")));
        btn.setValue(textOrEmpty(node, "value"));
        btn.setFlowName(textOrEmpty(node, "flowName"));
        // userList 持久化为字符串数组：[{"id":"u1","name":"张三",...}]
        btn.setUserList(parseUserList(node.get("userList")));
        // tips / target / flowParams 透传（启动业务配置）
        btn.setTips(textOrEmpty(node, "tips"));
        btn.setTarget(textOrEmpty(node, "target"));
        btn.setFlowParams(node.has("flowParams") ? node.get("flowParams") : null);
        return btn;
    }

    private static String textOrEmpty(JsonNode obj, String field) {
        if (obj == null || !obj.has(field) || obj.get(field).isNull()) return "";
        return obj.get(field).asText("");
    }

    /**
     * 把按钮的事件类型（前端语义）映射为后端按钮类型（runtime 语义）。
     */
    private static String mapEventToType(String event) {
        if (event == null) return "CUSTOM";
        return switch (event.toUpperCase()) {
            case "STARTFLOW" -> "START_FLOW";
            case "COMPLETE" -> "COMPLETE";
            case "AGREE" -> "AGREE";
            case "DISAGREE" -> "DISAGREE";
            case "REJECT" -> "REJECT";
            case "REJECT_TO_STEP" -> "REJECT_TO_STEP";
            case "WITHDRAW" -> "WITHDRAW";
            case "DELEGATE" -> "DELEGATE";
            case "TRANSFER" -> "TRANSFER";
            case "ADD_SIGN" -> "ADD_SIGN";
            case "REMOVE_SIGN" -> "REMOVE_SIGN";
            case "FORWARD" -> "FORWARD";
            case "CC" -> "CC";
            case "URGENT" -> "URGENT";
            case "PRINT" -> "PRINT";
            case "SAVE" -> "SAVE";
            case "CLOSE" -> "CLOSE";
            default -> "CUSTOM";
        };
    }

    private List<ButtonUser> parseUserList(JsonNode arr) {
        if (arr == null || !arr.isArray()) return Collections.emptyList();
        List<ButtonUser> users = new ArrayList<>(arr.size());
        for (JsonNode u : arr) {
            if (u == null || !u.isObject()) continue;
            ButtonUser user = new ButtonUser();
            user.setId(textOrEmpty(u, "id"));
            user.setName(textOrEmpty(u, "name"));
            user.setLoginame(textOrEmpty(u, "loginame"));
            user.setPhoto(textOrEmpty(u, "photo"));
            users.add(user);
        }
        return users;
    }

    // ============== DTO（runtime 内部使用，外部按需转换） ==============

    /**
     * 解析后的按钮项。
     */
    @lombok.Data
    public static class ResolvedButton {
        /** 排序（按 JSON 中位置） */
        private int sort;
        /** 按钮唯一 key（运行时渲染用） */
        private String key;
        /** 按钮显示文本（前端 operationConfig.button 字段） */
        private String label;
        /** 前端语义的事件名（startFlow/agree/reject/...） */
        private String event;
        /** 后端语义类型（START_FLOW/COMPLETE/...） */
        private String type;
        /** 启动业务按钮时：被启动业务的 processId */
        private String value;
        /** 启动业务按钮时：被启动业务的流程名（人类可读） */
        private String flowName;
        /** 指定人员列表（前端 userList 字段） */
        private List<ButtonUser> userList;
        /** 提示文案 */
        private String tips;
        /** 目标（按钮触发对象，可选） */
        private String target;
        /** 启动业务参数（JSON 数组透传） */
        private JsonNode flowParams;
    }

    /**
     * 按钮关联用户（运行时可见用户）。
     */
    @lombok.Data
    public static class ButtonUser {
        private String id;
        private String name;
        private String loginame;
        private String photo;
    }
}
