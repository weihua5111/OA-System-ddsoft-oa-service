package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.reservation.domain.entity.FeRsvTicketPrioRule;
import org.flowengine.reservation.domain.enums.PriorityEnum;
import org.flowengine.reservation.domain.repository.FeRsvTicketPrioRuleRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 工单优先级自动判定。
 * 20261007-chenweihua：报修/工单提交时按表单内容定优先级，判定结果直接决定走哪档 SLA。
 *
 * <p><b>多规则命中为什么必须取最严重</b>：假设三条规则分别是
 * 「影响人数 &gt; 100 → P3」「设备在生产区 → P2」「已停机 → P1」，
 * 某张工单同时命中「生产区」和「停机」。若取最不严重的结果，它会被判成 P3，
 * 于是按 P3 的宽松时限处理一起真实的停机事故。取最严重则判 P1，最多是把一次普通报修
 * 升级成紧急——代价是有人多打一个电话，收益是不会漏掉真正紧急的那次。
 * 反过来「只要有一条规则说不严重就不严重」等于让提交人避开那一条规则即可降级，
 * 这是可被利用的口子。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PriorityJudgeService {

    private final FeRsvTicketPrioRuleRepository prioRuleRepository;

    /** 比较符：大于 */
    private static final String OP_GT = "gt";
    /** 比较符：大于等于 */
    private static final String OP_GE = "ge";
    /** 比较符：等于 */
    private static final String OP_EQ = "eq";
    /** 比较符：在集合内（逗号分隔多值） */
    private static final String OP_IN = "in";
    /** 比较符：包含子串 */
    private static final String OP_CONTAINS = "contains";

    /** in / contains 的多值分隔符。存进 varchar(256) 的值形如 "V1,V2,V3" */
    private static final String MULTI_VALUE_SEPARATOR = ",";

    /**
     * 判定工单优先级。
     *
     * @param serviceId 服务 ID，可空（只按全局规则判）
     * @param formData  报修/工单表单数据，键为字段编码。允许值为任意类型（String/Number/Boolean/集合）
     * @return 生效优先级；无规则命中时返回 {@link PriorityEnum#P3}
     */
    public PriorityEnum judge(Long serviceId, Map<String, Object> formData) {
        // 先落一个 P3 兜底：没有任何规则命中时不该让调用方自己处理 null，
        // 判定优先级是每张工单都必须有值的，兜底值写在这里比散落在各处更可控
        PriorityEnum judged = PriorityEnum.P3;
        List<FeRsvTicketPrioRule> rules = prioRuleRepository.listEnabledForJudge(serviceId);
        if (rules.isEmpty()) {
            return judged;
        }
        Map<String, Object> data = formData == null ? Map.of() : formData;
        for (FeRsvTicketPrioRule rule : rules) {
            if (!match(rule, data)) {
                continue;
            }
            judged = PriorityEnum.moreSevere(judged, PriorityEnum.ofCode(rule.getTargetPrio()));
        }
        log.debug("优先级判定完成 serviceId={} 规则数={} 判定结果={}", serviceId, rules.size(), judged.getCode());
        return judged;
    }

    /**
     * 判断单条规则是否命中。
     *
     * <p>字段在表单里缺失时一律不命中，而不是当成空值去比较：
     * 报修单里没填「影响人数」，不代表影响人数是 0，
     * 按 0 判会命中「影响人数 &lt;= 0 → P4」这类兜底规则，把没填的事当成小事，
     * 这类静默降级比不判定更难发现。
     */
    private boolean match(FeRsvTicketPrioRule rule, Map<String, Object> data) {
        String fieldCode = rule.getFieldCode();
        if (fieldCode == null || fieldCode.isBlank()) {
            // 规则没配字段，配置本身就是错的，记日志但不让它影响其他规则
            log.warn("优先级规则配置异常：fieldCode 为空 ruleId={} name={}", rule.getId(), rule.getName());
            return false;
        }
        if (!data.containsKey(fieldCode)) {
            return false;
        }
        Object actual = data.get(fieldCode);
        if (actual == null) {
            return false;
        }
        String operator = rule.getOperator();
        String expected = rule.getValue();
        return switch (operator == null ? "" : operator) {
            case OP_GT -> compareNumber(actual, expected, true);
            case OP_GE -> compareNumber(actual, expected, false);
            case OP_EQ -> compareText(actual, expected);
            case OP_IN -> matchIn(actual, expected);
            case OP_CONTAINS -> containsText(actual, expected);
            // 未知比较符按不命中处理并告警：猜一个语义去比较，
            // 结果可能是「规则生效了但配错方向」，这比不生效更难排查
            default -> {
                log.warn("优先级规则比较符无法识别：operator={} ruleId={} name={}",
                        operator, rule.getId(), rule.getName());
                yield false;
            }
        };
    }

    /**
     * 数值比较（gt / ge）。
     *
     * <p>实际值先尽力转成数字，转不动（如填的是「很多」这类描述）就判不命中——
     * 让 String 与数字比较会抛 NumberFormatException，而异常会顺着提交接口冒到用户面前，
     * 表现是「报修提交失败」，实际上只是某条规则配错了，不该拦住报修。
     */
    /**
     * 数值比较。
     *
     * @param strict true=严格大于（gt），false=大于等于（ge）
     */
    private boolean compareNumber(Object actual, String expected, boolean strict) {
        BigDecimal left = toNumber(actual);
        BigDecimal right = toNumber(expected);
        if (left == null || right == null) {
            return false;
        }
        return strict ? left.compareTo(right) > 0 : left.compareTo(right) >= 0;
    }

    /** 文本相等（eq）。数值字段用 eq 时也按数值比，避免 "3" 与 3 判不等 */
    private boolean compareText(Object actual, String expected) {
        if (expected == null) {
            // 期望值为空时无法定义「等于什么」，判不命中而不是把实际值为空的项全判命中
            return false;
        }
        BigDecimal left = toNumber(actual);
        BigDecimal right = toNumber(expected);
        if (left != null && right != null) {
            return left.compareTo(right) == 0;
        }
        return String.valueOf(actual).trim().equalsIgnoreCase(expected.trim());
    }

    /** 落在集合内（in）：期望值按逗号分隔成多个候选 */
    private boolean matchIn(Object actual, String expected) {
        Set<String> candidates = splitMultiValue(expected);
        if (candidates.isEmpty()) {
            return false;
        }
        BigDecimal left = toNumber(actual);
        for (String candidate : candidates) {
            BigDecimal right = toNumber(candidate);
            // 同一批候选里可能混着数字与文本（如 "1,紧急"），逐个按自身类型比，
            // 哪一侧转不成数字就退回字符串比
            if (left != null && right != null) {
                if (left.compareTo(right) == 0) {
                    return true;
                }
                continue;
            }
            if (String.valueOf(actual).trim().equalsIgnoreCase(candidate)) {
                return true;
            }
        }
        return false;
    }

    /** 包含子串（contains）：多值字段（集合/数组）任一项命中即算命中 */
    private boolean containsText(Object actual, String expected) {
        if (expected == null || expected.isBlank()) {
            return false;
        }
        String needle = expected.trim();
        for (String item : flatten(actual)) {
            if (item != null && item.toLowerCase().contains(needle.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 把任意值摊平成字符串集合。
     *
     * <p>表单值可能是集合、数组（多选/多附件），contains 规则要能对其中任意一项生效，
     * 所以先摊平再逐项比，而不是直接 toString（那会得到 "[a, b]" 这种带括号的前缀，
     * 看似能 contains 命中，实际会把分隔符也当成内容的一部分，比出用户没配过的规则）。
     */
    private List<String> flatten(Object actual) {
        List<String> result = new ArrayList<>();
        if (actual instanceof Collection<?> collection) {
            for (Object item : collection) {
                if (item != null) {
                    result.add(String.valueOf(item));
                }
            }
            return result;
        }
        if (actual instanceof Object[] array) {
            for (Object item : array) {
                if (item != null) {
                    result.add(String.valueOf(item));
                }
            }
            return result;
        }
        result.add(String.valueOf(actual));
        return result;
    }

    /** 按逗号切分多值并去空白、去空项 */
    private Set<String> splitMultiValue(String expected) {
        Set<String> result = new LinkedHashSet<>();
        if (expected == null || expected.isBlank()) {
            return result;
        }
        for (String item : expected.split(MULTI_VALUE_SEPARATOR)) {
            String trimmed = item.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    /**
     * 尽力把值转成数字，转不动返回 null。
     *
     * <p>布尔值也参与转换（true → 1）：报修单里「是否停机」常以布尔提交，
     * 而规则可能配成 ge 1，不转的话规则永不命中，且现象是「配了没效果」，极难自查。
     */
    private BigDecimal toNumber(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        if (value instanceof Boolean bool) {
            return bool ? BigDecimal.ONE : BigDecimal.ZERO;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
