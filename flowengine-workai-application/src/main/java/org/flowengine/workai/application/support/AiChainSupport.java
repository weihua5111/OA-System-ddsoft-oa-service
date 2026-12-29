package org.flowengine.workai.application.support;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 多步链式计划支撑（PLAN §1.1）：
 * <ul>
 *   <li>{@link #validatePlan}：计划发布前校验 stepId 唯一、dependsOn/占位符只能引用排在前面的步骤，
 *       拒绝前向引用、自引用与环引用（AI_PLAN_INVALID 422）；</li>
 *   <li>{@link #resolveArgs}：执行某步前从已完成前序步骤的动作结果载荷（state.stepResults[stepId]，
 *       即事件 tool.completed.result.data / 该步 out.result）解析 {@code {{steps.<stepId>.<path>}}} 占位符。
 *       整体占位符替换为原类型 JSON 值；嵌入字符串仅允许标量插值，对象/数组插值视为未解析；
 *       解析失败抛 AI_CHAIN_INPUT_UNRESOLVED（422，message 含 stepId 与占位符原文），禁止空值/猜值硬调。</li>
 * </ul>
 * 纯函数、无 Spring/网络依赖，便于单测。
 */
public final class AiChainSupport {

    /** 占位符：{{steps.s1.todos.0.taskId}} / {{steps.s1.todos[0].taskId}}（[0] 与 .0 等价）。 */
    private static final Pattern PLACEHOLDER = Pattern.compile(
            "\\{\\{\\s*steps\\.([A-Za-z0-9_-]+)\\.([A-Za-z0-9_.\\[\\]-]+?)\\s*\\}\\}", Pattern.DOTALL);

    private AiChainSupport() {
    }

    /** 单个占位符引用（用于事件摘要与校验）。 */
    public record PlaceholderRef(String stepId, String path, String raw) {
    }

    /** 解析结果：新 args（不修改入参）+ 本次实际解析的占位符摘要。 */
    public record ResolveResult(Map<String, Object> args, List<PlaceholderRef> resolved) {
    }

    // ==================== 计划静态校验 ====================

    /**
     * 校验链引用合法性。非法时抛 {@link AiRunFailure}（AI_PLAN_INVALID / 422）。
     * 向后兼容：步骤不含 dependsOn/占位符时直接通过（单步计划）。
     */
    public static void validatePlan(List<Map<String, Object>> plan) {
        if (plan == null || plan.isEmpty()) {
            return;
        }
        Map<String, Integer> indexById = new LinkedHashMap<>();
        for (int i = 0; i < plan.size(); i++) {
            Map<String, Object> step = plan.get(i);
            String stepId = str(step == null ? null : step.get("stepId"));
            if (stepId.isEmpty()) {
                throw invalid("第 " + (i + 1) + " 步缺少 stepId，无法校验链式引用");
            }
            if (indexById.containsKey(stepId)) {
                throw invalid("计划存在重复 stepId：" + stepId);
            }
            indexById.put(stepId, i);
        }
        for (int i = 0; i < plan.size(); i++) {
            Map<String, Object> step = plan.get(i);
            String stepId = str(step.get("stepId"));
            int selfIndex = i;
            // 1) dependsOn 声明
            Object deps = step.get("dependsOn");
            if (deps != null) {
                if (!(deps instanceof List<?> depList)) {
                    throw invalid("步骤 " + stepId + " 的 dependsOn 必须是数组");
                }
                for (Object depRaw : depList) {
                    String dep = str(depRaw);
                    if (dep.isEmpty()) {
                        throw invalid("步骤 " + stepId + " 的 dependsOn 含空 stepId");
                    }
                    Integer depIndex = indexById.get(dep);
                    if (depIndex == null) {
                        throw invalid("步骤 " + stepId + " dependsOn 引用了不存在的步骤：" + dep);
                    }
                    if (depIndex == selfIndex) {
                        throw invalid("步骤 " + stepId + " 存在自引用依赖（环引用）");
                    }
                    if (depIndex > selfIndex) {
                        throw invalid("步骤 " + stepId + " 前向引用了后面的步骤 " + dep
                                + "（链式计划只允许引用排在前面的步骤，环/前向引用拒绝执行）");
                    }
                }
            }
            // 2) args 内占位符引用（递归 Map/List/字符串）
            for (PlaceholderRef ref : collectPlaceholders(step.get("args"))) {
                Integer refIndex = indexById.get(ref.stepId());
                if (refIndex == null) {
                    throw invalid("步骤 " + stepId + " 的占位符 " + ref.raw() + " 引用了不存在的步骤 "
                            + ref.stepId());
                }
                if (refIndex == selfIndex) {
                    throw invalid("步骤 " + stepId + " 的占位符 " + ref.raw() + " 自引用（环引用），拒绝执行");
                }
                if (refIndex > selfIndex) {
                    throw invalid("步骤 " + stepId + " 的占位符 " + ref.raw()
                            + " 前向引用了后面的步骤（只允许引用排在前面的步骤，环/前向引用拒绝执行）");
                }
            }
        }
    }

    private static AiRunFailure invalid(String message) {
        return new AiRunFailure("AI_PLAN_INVALID", "链式计划校验失败：" + message, 422, true);
    }

    /** 递归收集 args 中全部占位符（不去重，保留原文）。 */
    public static List<PlaceholderRef> collectPlaceholders(Object node) {
        List<PlaceholderRef> out = new ArrayList<>();
        collect(node, out);
        return out;
    }

    @SuppressWarnings("unchecked")
    private static void collect(Object node, List<PlaceholderRef> out) {
        if (node instanceof Map<?, ?> map) {
            for (Object v : map.values()) {
                collect(v, out);
            }
        } else if (node instanceof List<?> list) {
            for (Object v : list) {
                collect(v, out);
            }
        } else if (node instanceof String s) {
            Matcher m = PLACEHOLDER.matcher(s);
            while (m.find()) {
                out.add(new PlaceholderRef(m.group(1), normalizePath(m.group(2)), m.group(0)));
            }
        }
    }

    // ==================== 运行时解析 ====================

    /**
     * 解析某步 args 中的全部占位符。
     *
     * @param args        计划步骤原始 args（不修改）
     * @param stepResults key=stepId，value=该步动作结果载荷（out.result / 事件 result.data）
     * @param currentStepId 当前步骤 id（仅用于错误信息）
     * @return 解析后的新 args 与解析摘要
     * @throws AiRunFailure AI_CHAIN_INPUT_UNRESOLVED 422
     */
    public static ResolveResult resolveArgs(Map<String, Object> args, Map<String, Object> stepResults,
                                            String currentStepId) {
        Map<String, Object> root = args == null ? new LinkedHashMap<>() : args;
        List<PlaceholderRef> resolved = new ArrayList<>();
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : root.entrySet()) {
            out.put(e.getKey(), resolveNode(e.getValue(), stepResults, currentStepId, resolved));
        }
        return new ResolveResult(out, resolved);
    }

    @SuppressWarnings("unchecked")
    private static Object resolveNode(Object node, Map<String, Object> stepResults, String currentStepId,
                                      List<PlaceholderRef> resolved) {
        if (node instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : map.entrySet()) {
                copy.put(String.valueOf(e.getKey()),
                        resolveNode(e.getValue(), stepResults, currentStepId, resolved));
            }
            return copy;
        }
        if (node instanceof List<?> list) {
            List<Object> copy = new ArrayList<>();
            for (Object item : list) {
                copy.add(resolveNode(item, stepResults, currentStepId, resolved));
            }
            return copy;
        }
        if (node instanceof String s) {
            return resolveString(s, stepResults, currentStepId, resolved);
        }
        return node;
    }

    private static Object resolveString(String s, Map<String, Object> stepResults, String currentStepId,
                                        List<PlaceholderRef> resolved) {
        Matcher whole = PLACEHOLDER.matcher(s.trim());
        if (whole.matches()) {
            PlaceholderRef ref = new PlaceholderRef(whole.group(1), normalizePath(whole.group(2)), whole.group(0));
            Object value = lookup(ref, stepResults, currentStepId);
            resolved.add(ref);
            return value;
        }
        Matcher m = PLACEHOLDER.matcher(s);
        if (!m.find()) {
            return s;
        }
        StringBuilder sb = new StringBuilder();
        int last = 0;
        do {
            sb.append(s, last, m.start());
            PlaceholderRef ref = new PlaceholderRef(m.group(1), normalizePath(m.group(2)), m.group(0));
            Object value = lookup(ref, stepResults, currentStepId);
            if (value instanceof Map<?, ?> || value instanceof List<?>) {
                throw unresolved(currentStepId, ref, "占位符嵌入字符串时仅支持标量插值，对象/数组不能直接插入文本");
            }
            sb.append(value == null ? "" : String.valueOf(value));
            resolved.add(ref);
            last = m.end();
        } while (m.find());
        sb.append(s, last, s.length());
        return sb.toString();
    }

    /**
     * 从已完成步骤结果取值。兼容三种存放形态：
     * 1) state.stepResults[sid] = 动作 result 载荷（PLAN 规范形态，路径对照 output.json）；
     * 2) 存放的是 tool.completed.result 包装对象（含 data 键）；
     * 3) 路径显式带 data. 前缀。
     */
    private static Object lookup(PlaceholderRef ref, Map<String, Object> stepResults, String currentStepId) {
        Object stored = stepResults == null ? null : stepResults.get(ref.stepId());
        if (stored == null) {
            throw unresolved(currentStepId, ref, "前序步骤 " + ref.stepId + " 尚无结果（可能未执行或已被清理）");
        }
        List<Object> roots = new ArrayList<>();
        roots.add(stored);
        if (stored instanceof Map<?, ?> sm) {
            Object data = sm.get("data");
            if (data instanceof Map<?, ?>) {
                roots.add(data);
            }
            Object result = sm.get("result");
            if (result instanceof Map<?, ?> rm) {
                roots.add(rm);
                if (rm.get("data") instanceof Map<?, ?> rd) {
                    roots.add(rd);
                }
            }
        }
        List<String> segments = splitPath(ref.path());
        List<List<String>> variants = new ArrayList<>();
        variants.add(segments);
        if (!segments.isEmpty() && "data".equals(segments.get(0))) {
            variants.add(segments.subList(1, segments.size()));
        }
        for (Object root : roots) {
            for (List<String> variant : variants) {
                Object value = traverse(root, variant);
                if (value != null) {
                    return value;
                }
            }
        }
        throw unresolved(currentStepId, ref, "路径 " + ref.path() + " 在步骤 " + ref.stepId
                + " 的结果中不存在或值为 null（禁止用空值/猜值硬调）");
    }

    /** 按 . 与 [] 分段；todos[0].taskId → [todos,0,taskId]。 */
    static List<String> splitPath(String path) {
        String normalized = normalizePath(path);
        List<String> segments = new ArrayList<>();
        for (String part : normalized.split("\\.")) {
            if (!part.isEmpty()) {
                segments.add(part);
            }
        }
        return segments;
    }

    /** [0] 语法归一为 .0：a[0].b → a.0.b；a[0] → a.0。 */
    static String normalizePath(String path) {
        if (path == null) {
            return "";
        }
        return path.replace('[', '.').replace("]", "").replaceAll("\\.+", ".")
                .replaceAll("^\\.|\\.$", "");
    }

    private static Object traverse(Object root, List<String> segments) {
        Object cur = root;
        for (String seg : segments) {
            if (cur == null) {
                return null;
            }
            if (cur instanceof Map<?, ?> map) {
                cur = map.get(seg);
            } else if (cur instanceof List<?> list) {
                Integer idx = parseIndex(seg);
                if (idx == null || idx < 0 || idx >= list.size()) {
                    return null;
                }
                cur = list.get(idx);
            } else {
                return null;
            }
        }
        return cur;
    }

    private static Integer parseIndex(String seg) {
        if (seg == null || seg.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(seg);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static AiRunFailure unresolved(String currentStepId, PlaceholderRef ref, String reason) {
        return new AiRunFailure("AI_CHAIN_INPUT_UNRESOLVED",
                "步骤 " + currentStepId + " 的链式占位符 " + ref.raw() + " 解析失败：" + reason
                        + "；该步及依赖它的后续步骤不执行，请补齐前序数据或修正占位符路径", 422, false);
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }
}
