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
 * 运行时协同规则解析器（PR #R9）—— 把 {@code fe_wf_step_setting_legacy.collaboration_config}
 * 解析为运行时可直接消费的协同规则对象（加签 / 会签 / 抄送 / 比例阈值等）。
 *
 * <h3>背景</h3>
 * <p>步骤设置中 Tab 7（协同工作）保存的结构化 JSON 此前仅落库，运行时未被读取。本类提供：
 * <ul>
 *   <li>{@link #resolve(String, Integer, String)} —— 取该 step 的全部协同规则</li>
 *   <li>{@link #resolveByType(String, Integer, String, String)} —— 按协同类型筛选（如只取加签）</li>
 *   <li>{@link #resolvePassRatio} —— 计算当前已通过比例是否达到阈值</li>
 *   <li>{@link #resolveCcTargets} —— 解析抄送目标用户清单（与 TaskUserResolveEngine 协作）</li>
 * </ul>
 *
 * <h3>JSON Schema（约定）</h3>
 * <pre>
 * {
 *   "addSign":    { "enabled": true, "users": ["u1","u2"], "mode": "SEQUENTIAL" },
 *   "countersign":{ "enabled": true, "users": ["u3"],   "mode": "PARALLEL",
 *                   "passRatio": 0.6, "minCount": 2 },
 *   "cc":         { "enabled": true, "users": ["u4","u5"], "strategy": "ALL" }
 * }
 * </pre>
 *
 * <h3>健壮性</h3>
 * <p>JSON 解析失败 → 返回空规则（不抛错），上游调用方根据规则 isEmpty() 走默认分支。
 *
 * <p>【20260806-P1-fix #R9】
 * @author 陈伟华
 * @since 2026-08-06
 */
@Component
@RequiredArgsConstructor
public class RuntimeCollaborationResolver {

    private static final Logger log = LoggerFactory.getLogger(RuntimeCollaborationResolver.class);

    private final StepSettingLegacyRepository stepSettingRepository;
    private final ObjectMapper objectMapper;

    /**
     * 取当前 step 的全部协同规则。
     */
    public CollaborationRuleSet resolve(String modelId, Integer procVersion, String stepId) {
        if (modelId == null || modelId.isBlank() || stepId == null || stepId.isBlank()) {
            return CollaborationRuleSet.empty();
        }
        Integer ver = procVersion != null && procVersion >= 1 ? procVersion : 1;
        var poOpt = stepSettingRepository.findOne(modelId, ver, stepId);
        if (poOpt.isEmpty()) {
            return CollaborationRuleSet.empty();
        }
        String json = poOpt.get().getCollaborationConfig();
        if (json == null || json.isBlank()) {
            return CollaborationRuleSet.empty();
        }
        return parse(json);
    }

    /**
     * 按协同类型取单条规则（addSign / countersign / cc）。
     */
    public Rule resolveByType(String modelId, Integer procVersion, String stepId, String type) {
        CollaborationRuleSet set = resolve(modelId, procVersion, stepId);
        if (set == null || set.isEmpty()) return null;
        return switch (type == null ? "" : type.toLowerCase()) {
            case "addsign" -> set.getAddSign();
            case "countersign" -> set.getCountersign();
            case "cc" -> set.getCc();
            default -> null;
        };
    }

    /**
     * 计算当前已通过 / 总数 是否达到协同规则阈值。
     *
     * @param rule        协同规则（countersign 类型）
     * @param approvedCount 当前已通过人数
     * @param totalCount    总人数
     * @return true 表示已通过阈值，false 表示未通过
     */
    public boolean resolvePassRatio(Rule rule, int approvedCount, int totalCount) {
        if (rule == null || !Boolean.TRUE.equals(rule.getEnabled())) {
            return false;
        }
        // 通过比例模式
        if (rule.getPassRatio() != null && totalCount > 0) {
            double currentRatio = (double) approvedCount / (double) totalCount;
            return currentRatio >= rule.getPassRatio();
        }
        // 最小通过人数模式
        if (rule.getMinCount() != null) {
            return approvedCount >= rule.getMinCount();
        }
        // 兜底：所有人通过才通过
        return totalCount > 0 && approvedCount >= totalCount;
    }

    /**
     * 解析抄送目标用户 ID 列表。
     *
     * @param rule 协同规则（cc 类型）
     * @return 用户 ID 列表（不含空值），空列表表示无抄送
     */
    public List<String> resolveCcTargets(Rule rule) {
        if (rule == null || !Boolean.TRUE.equals(rule.getEnabled())) {
            return Collections.emptyList();
        }
        List<String> users = rule.getUsers();
        if (users == null || users.isEmpty()) return Collections.emptyList();
        List<String> result = new ArrayList<>(users.size());
        for (String u : users) {
            if (u != null && !u.isBlank()) {
                result.add(u);
            }
        }
        return result;
    }

    /**
     * JSON 字符串 → 规则集（私有，便于单测覆盖）。
     */
    CollaborationRuleSet parse(String json) {
        JsonNode root;
        try {
            root = objectMapper.readTree(json);
        } catch (Exception ex) {
            log.warn("[RuntimeCollaborationResolver] collaboration_config JSON 解析失败: {}", ex.getMessage());
            return CollaborationRuleSet.empty();
        }
        if (root == null || !root.isObject()) {
            return CollaborationRuleSet.empty();
        }
        CollaborationRuleSet set = new CollaborationRuleSet();
        set.setAddSign(toRule(root.get("addSign")));
        set.setCountersign(toRule(root.get("countersign")));
        set.setCc(toRule(root.get("cc")));
        // 兼容旧的 "addSignRule" / "countersignRule" 命名
        if (set.getAddSign() == null) set.setAddSign(toRule(root.get("addSignRule")));
        if (set.getCountersign() == null) set.setCountersign(toRule(root.get("countersignRule")));
        return set;
    }

    private Rule toRule(JsonNode node) {
        if (node == null || !node.isObject()) return null;
        Rule rule = new Rule();
        rule.setEnabled(node.has("enabled") && node.get("enabled").asBoolean(false));
        rule.setMode(textOrNull(node, "mode"));
        rule.setStrategy(textOrNull(node, "strategy"));
        if (node.has("passRatio") && node.get("passRatio").isNumber()) {
            rule.setPassRatio(node.get("passRatio").asDouble());
        }
        if (node.has("minCount") && node.get("minCount").isInt()) {
            rule.setMinCount(node.get("minCount").asInt());
        }
        rule.setUsers(parseStringArray(node.get("users")));
        return rule;
    }

    private List<String> parseStringArray(JsonNode arr) {
        if (arr == null || !arr.isArray()) return Collections.emptyList();
        List<String> result = new ArrayList<>(arr.size());
        Iterator<JsonNode> it = arr.elements();
        while (it.hasNext()) {
            JsonNode v = it.next();
            if (v == null || v.isNull()) continue;
            String s = v.isTextual() ? v.asText() : v.toString();
            if (s != null && !s.isBlank()) result.add(s);
        }
        return result;
    }

    private static String textOrNull(JsonNode obj, String field) {
        if (obj == null || !obj.has(field) || obj.get(field).isNull()) return null;
        return obj.get(field).asText();
    }

    // ============== DTO ==============

    /**
     * 协同规则集合（加签 / 会签 / 抄送 三类规则的容器）。
     */
    @lombok.Data
    public static class CollaborationRuleSet {
        private Rule addSign;
        private Rule countersign;
        private Rule cc;

        public boolean isEmpty() {
            return (addSign == null || !Boolean.TRUE.equals(addSign.getEnabled()))
                    && (countersign == null || !Boolean.TRUE.equals(countersign.getEnabled()))
                    && (cc == null || !Boolean.TRUE.equals(cc.getEnabled()));
        }

        public static CollaborationRuleSet empty() {
            return new CollaborationRuleSet();
        }
    }

    /**
     * 单条协同规则。
     */
    @lombok.Data
    public static class Rule {
        /** 是否启用 */
        private Boolean enabled;
        /**
         * 加签模式：SEQUENTIAL（依次加签）/ PARALLEL（并行加签）
         * <p>会签模式：本字段同义（顺序 vs 并行）
         */
        private String mode;
        /**
         * 抄送策略：ALL（所有配置的人都抄送）/ FIRST（仅第一个）/ RANDOM（随机一个）
         */
        private String strategy;
        /** 通过比例（0.0 - 1.0），仅会签生效 */
        private Double passRatio;
        /** 最小通过人数（passRatio 缺省时使用） */
        private Integer minCount;
        /** 用户 ID 列表（运行时与 starter/role/userGroup 解析后的实际 userId 合并） */
        private List<String> users;
    }
}
