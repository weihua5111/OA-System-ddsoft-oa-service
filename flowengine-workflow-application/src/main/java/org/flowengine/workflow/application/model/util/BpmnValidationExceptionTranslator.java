package org.flowengine.workflow.application.model.util;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * BPMN 校验异常翻译器
 *
 * <p>Flowable 引擎在解析 BPMN XML 时如果发现结构不合法，会抛带 "Errors while parsing:" 前缀的异常，
 * 内部是 [Validation set: ... | Problem: 'xxx'] : 描述 - [Extra info : ...] 的英文格式。
 * 直接把这段英文抛到前端非常不友好，本类负责把这类异常翻译成人话。
 *
 * <p>翻译策略：
 * <ol>
 *   <li>先识别 Problem 字段（最关键的错误代号）</li>
 *   <li>匹配对应的中文模板</li>
 *   <li>从 Extra info 里提取节点 id / activityName / processDefinitionId 等附加上下文</li>
 *   <li>组装成"流程图不合法：[中文描述]（节点：xxx）"</li>
 * </ol>
 *
 * <p>未识别的 Problem 退化为"BPMN 流程图不合法，请检查后重试"，原始 message 放在括号里供日志排查。
 *
 * @author 陈伟华
 */
public final class BpmnValidationExceptionTranslator {

    private BpmnValidationExceptionTranslator() {}

    // 解析 [Validation set: 'xxx' | Problem: 'yyy'] 这段
    private static final Pattern PROBLEM_PATTERN = Pattern.compile(
            "Problem:\\s*'([^']+)'");
    // 解析 [Extra info : processDefinitionId = XXX | id = YYY | activityName = ZZZ | ...]
    private static final Pattern EXTRA_INFO_PATTERN = Pattern.compile(
            "\\[Extra info\\s*:\\s*([^]]+)]");

    /** Problem 代号 → 中文模板。模板里 {id} 会被替换为 Extra info 里的节点 id，{name} 会被替换为 activityName */
    private static final Map<String, String> PROBLEM_TEMPLATES = new LinkedHashMap<>();

    static {
        // 排他网关
        PROBLEM_TEMPLATES.put("flowable-exclusive-gateway-no-outgoing-seq-flow",
                "排他网关 {name}（id={id}）缺少出向连线，请检查后重试");
        // 排他网关默认序列流缺失
        PROBLEM_TEMPLATES.put("flowable-exclusive-gateway-no-default-seq-flow",
                "排他网关 {name}（id={id}）缺少默认分支（default sequence flow），请检查后重试");
        // 并行网关
        PROBLEM_TEMPLATES.put("flowable-parallel-gateway-no-outgoing-seq-flow",
                "并行网关 {name}（id={id}）缺少出向连线，请检查后重试");
        PROBLEM_TEMPLATES.put("flowable-parallel-gateway-no-incoming-seq-flow",
                "并行网关 {name}（id={id}）缺少入向连线，请检查后重试");
        // 包容网关
        PROBLEM_TEMPLATES.put("flowable-inclusive-gateway-no-outgoing-seq-flow",
                "包容网关 {name}（id={id}）缺少出向连线，请检查后重试");
        PROBLEM_TEMPLATES.put("flowable-inclusive-gateway-no-incoming-seq-flow",
                "包容网关 {name}（id={id}）缺少入向连线，请检查后重试");
        // 事件网关
        PROBLEM_TEMPLATES.put("flowable-event-based-gateway-no-outgoing-seq-flow",
                "事件网关 {name}（id={id}）缺少出向连线，请检查后重试");
        // 连线
        PROBLEM_TEMPLATES.put("flowable-seq-flow-no-source",
                "连线（id={id}）缺少源节点（sourceRef），请检查后重试");
        PROBLEM_TEMPLATES.put("flowable-seq-flow-no-target",
                "连线（id={id}）缺少目标节点（targetRef），请检查后重试");
        // 活动缺少进出连线
        PROBLEM_TEMPLATES.put("flowable-activity-has-no-incoming-sequence-flow",
                "活动 {name}（id={id}）缺少入向连线，请检查后重试");
        PROBLEM_TEMPLATES.put("flowable-activity-has-no-outgoing-sequence-flow",
                "活动 {name}（id={id}）缺少出向连线，请检查后重试");
        // 开始/结束事件
        PROBLEM_TEMPLATES.put("flowable-no-start-event",
                "流程必须包含一个开始事件，请添加开始节点后重试");
        PROBLEM_TEMPLATES.put("flowable-no-end-event",
                "流程必须包含至少一个结束事件，请添加结束节点后重试");
        PROBLEM_TEMPLATES.put("flowable-multiple-start-events",
                "流程只能有一个开始事件，请删除多余的开始节点");
        // 子流程
        PROBLEM_TEMPLATES.put("flowable-subprocess-has-no-end-event",
                "子流程 {name}（id={id}）缺少结束事件，请检查后重试");
        // 循环
        PROBLEM_TEMPLATES.put("flowable-has-cycle",
                "流程存在循环依赖，请检查后重试");
        // 通用 BPMN 结构
        PROBLEM_TEMPLATES.put("flowable-bpmn-model-attribute-not-supported",
                "流程图使用了不支持的属性，请检查后重试");
        PROBLEM_TEMPLATES.put("flowable-duplicate-process-definition",
                "同名的流程已存在，请修改流程 id 后重试");
    }

    /**
     * 把 Flowable 抛出的异常 message 翻译成中文友好提示。
     * 如果不属于 Flowable 校验异常类型（不包含 "Errors while parsing" 关键字），
     * 返回 null，由调用方决定怎么兜底。
     *
     * @param rawMessage Flowable 异常的 getMessage()
     * @return 中文翻译，如果不属于校验异常返回 null
     */
    public static String translate(String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            return null;
        }
        // 只翻译"Errors while parsing:"这一类校验异常，其他类型（如网络/IO/NPE）保持原状
        if (!rawMessage.contains("Errors while parsing")) {
            return null;
        }

        // 提取 Problem 代号
        Matcher pm = PROBLEM_PATTERN.matcher(rawMessage);
        String problem = pm.find() ? pm.group(1) : null;

        // 提取 Extra info（用于拿到节点 id / activityName / processDefinitionId）
        Matcher em = EXTRA_INFO_PATTERN.matcher(rawMessage);
        String extraInfo = em.find() ? em.group(1).trim() : "";

        String nodeId = extractField(extraInfo, "id");
        String nodeName = extractField(extraInfo, "activityName");
        String procDefId = extractField(extraInfo, "processDefinitionId");

        String friendly;
        if (problem != null && PROBLEM_TEMPLATES.containsKey(problem)) {
            String template = PROBLEM_TEMPLATES.get(problem);
            friendly = template
                    .replace("{id}", nodeId != null ? nodeId : "?")
                    .replace("{name}", nodeName != null ? nodeName : "（未命名）");
        } else {
            // 未识别的 Problem：退化提示 + 原始 Problem 代号（方便日志查询）
            friendly = "BPMN 流程图不合法（" + (problem != null ? problem : "未知校验项")
                    + "），请在流程设计器中修正后重试";
        }

        // 把 processDefinitionId 也带上（用户可能同时操作多个流程）
        if (procDefId != null && !procDefId.isBlank() && !procDefId.equals(nodeId)) {
            friendly = friendly + "（流程：" + procDefId + "）";
        }
        return friendly;
    }

    /**
     * 从 Extra info 字符串 "key1 = val1 | key2 = val2 | ..." 里提取指定 key 的值。
     */
    private static String extractField(String extraInfo, String key) {
        if (extraInfo == null || extraInfo.isBlank()) {
            return null;
        }
        // 按 | 分割
        for (String part : extraInfo.split("\\|")) {
            String trimmed = part.trim();
            int eq = trimmed.indexOf('=');
            if (eq > 0) {
                String k = trimmed.substring(0, eq).trim();
                if (k.equals(key)) {
                    return trimmed.substring(eq + 1).trim();
                }
            }
        }
        return null;
    }
}
