package org.flowengine.partner.application.support;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Map;

/**
 * 统一审批 SLA 纯计算（契约 05 卷 §5.9 专项族 workflow，真源 demo/workflow.ts SLA_RULES / slaTextOf / slaStateOf）。
 * 20261116-chenweihua：纯函数、无状态、不依赖 Spring。
 *
 * <p>时限上界取 maxDays：区间型规则（如询比价 T+5~10）允许提前完成，但超时判定用上界——
 * 超过 T+max 仍未处理才算超时，这样「临期」才有意义。剩余天数 = maxDays − 已过自然日（今天 − 提交日）。
 * slaResult：remain&lt;0 → overdue；remain≤SLA_DUE_SOON_DAYS(1) → due；否则 normal。
 * 未知 source 优雅回落（无规则 → normal、剩余 0），不抛错（入参形状校验在应用层）。
 *
 * <p>列表排序权重（demo approvalTasks）：已处理 3 → 超时 0 → 临期 1 → 常规 2，同级按剩余天数升序。
 * 跨 source 派生计算，零裸 SQL，故由应用层内存排序+分页。
 */
public final class PartnerWorkflowSla {

    /** 临期提醒提前天数：剩余时限不足该值即标「临期」（demo SLA_DUE_SOON_DAYS） */
    public static final int SLA_DUE_SOON_DAYS = 1;

    /** SLA 时限规则（demo SLA_RULES 逐字）：minDays/maxDays 区间 + 超时升级角色 */
    public record SlaRule(int minDays, int maxDays, String escalateTo) {
    }

    private static final Map<String, SlaRule> SLA_RULES = Map.ofEntries(
            Map.entry("admission", new SlaRule(3, 3, "采购总监")),
            Map.entry("sourcing", new SlaRule(5, 10, "采购经理")),
            Map.entry("purchase_order", new SlaRule(1, 2, "采购经理")),
            Map.entry("price_protection", new SlaRule(5, 5, "财务总监")),
            Map.entry("incentive", new SlaRule(5, 10, "财务总监")),
            Map.entry("tier", new SlaRule(10, 10, "采购总监")),
            Map.entry("exit", new SlaRule(5, 10, "采购总监")),
            Map.entry("contract", new SlaRule(3, 7, "法务负责人"))
    );

    private PartnerWorkflowSla() {
    }

    /** 取 SLA 规则；未知 source 返回 null */
    public static SlaRule ruleOf(String source) {
        return source == null ? null : SLA_RULES.get(source);
    }

    /** SLA 时限描述：单档 T+n，区间 T+n~m；未知 source 返回空串 */
    public static String slaTextOf(String source) {
        SlaRule rule = ruleOf(source);
        if (rule == null) {
            return "";
        }
        return rule.minDays() == rule.maxDays()
                ? "T+" + rule.maxDays()
                : "T+" + rule.minDays() + "~" + rule.maxDays();
    }

    /** 已过自然日（今天 − 提交日，demo daysFromToday）；提交日空/非法按 0 兜底 */
    public static long elapsedDaysOf(String submittedAt, LocalDate today) {
        LocalDate submitted = PortalTradeCalc.parseDate(submittedAt);
        if (submitted == null || today == null) {
            return 0L;
        }
        return ChronoUnit.DAYS.between(submitted, today);
    }

    /** 剩余天数 = maxDays − 已过自然日；未知 source 回落 0 */
    public static long remainDaysOf(String source, String submittedAt, LocalDate today) {
        SlaRule rule = ruleOf(source);
        if (rule == null) {
            return 0L;
        }
        return rule.maxDays() - elapsedDaysOf(submittedAt, today);
    }

    /** SLA 判定结果：overdue / due / normal；未知 source 回落 normal */
    public static String slaResultOf(String source, String submittedAt, LocalDate today) {
        SlaRule rule = ruleOf(source);
        if (rule == null) {
            return "normal";
        }
        long remain = rule.maxDays() - elapsedDaysOf(submittedAt, today);
        if (remain < 0) {
            return "overdue";
        }
        if (remain <= SLA_DUE_SOON_DAYS) {
            return "due";
        }
        return "normal";
    }

    /** 排序权重（demo approvalTasks）：已处理 3 / 超时 0 / 临期 1 / 常规 2 */
    public static int weightOf(String slaResult, boolean open) {
        if (!open) {
            return 3;
        }
        if ("overdue".equals(slaResult)) {
            return 0;
        }
        if ("due".equals(slaResult)) {
            return 1;
        }
        return 2;
    }
}
