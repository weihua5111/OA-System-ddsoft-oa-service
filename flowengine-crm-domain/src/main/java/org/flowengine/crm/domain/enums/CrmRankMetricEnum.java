package org.flowengine.crm.domain.enums;

import java.util.Arrays;

/**
 * 排行的指标口径。
 *
 * <p>20261031-chenweihua：原型《个人排名》《部门排名》各有 8 张图，
 * 8 张图的差别只在「按哪个数排序、统计条上摆哪几个数」——
 * 所以做成一个页面 + 8 个指标集，而不是 16 个页面。
 *
 * <p><b>为什么口径要认全</b>：原来后端只认 amount / count / customer 三个口径，
 * 前端 8 个指标集里有 7 个取不到自己的数，全部**回落成成交额排行** ——
 * 同一个数字换 7 个名字展示，看上去像有 8 张报表，其实只有 1 张。
 * 回落等于骗人，所以这里把 8 个指标集全认出来，取不到就是取不到。
 *
 * <p><b>兼容旧口径</b>：AMOUNT / COUNT / CUSTOMER 三个是旧契约，
 * 办公域的业绩完成度页与提成页在用（见 {@code CrmStatApplicationService#rank}），
 * 它们的口径与本枚举一一对应，不能删。
 */
public enum CrmRankMetricEnum {

    /** 成交金额：统计条 = 目标金额 / 成交金额 / 完成率；按成交金额排 */
    DEAL_AMOUNT("dealAmount", "成交金额"),

    /** 线索/商机/客户/订单数量：统计条 = 四个数量；按订单数量排 */
    BIZ_COUNT("bizCount", "线索/商机/客户/订单数量"),

    /** 成交订单：统计条 = 成交金额 / 成交订单 / 成交产品数量 / 平均客单价；按成交订单数排 */
    DEAL_ORDER("dealOrder", "成交订单"),

    /** 回款金额：统计条 = 回款金额 / 回款次数 / 逾期数量 / 开票金额；按回款金额排 */
    PAYMENT("payment", "回款金额"),

    /** 线索转化率：统计条 = 新增线索 / 已转客户 / 转化率；按转化率排 */
    LEAD_RATE("leadRate", "线索转化率"),

    /** 利润率：统计条 = 成交金额 / 费用金额 / 利润率；按利润率排 */
    PROFIT("profit", "利润率"),

    /** 跟进次数：统计条 = 跟进次数 / 拜访次数 / 签到次数；按跟进次数排 */
    FOLLOWUP("followup", "跟进次数"),

    /** 有效呼出：统计条 = 呼出次数 / 有效呼出 / 呼入次数；按有效呼出数排 */
    CALL("call", "有效呼出"),

    /** 兼容旧口径：成交额（办公域业绩完成度页、提成页在用） */
    AMOUNT("amount", "成交额"),

    /** 兼容旧口径：订单数 */
    COUNT("count", "订单数"),

    /** 兼容旧口径：新增客户数 */
    CUSTOMER("customer", "新增客户数");

    private final String code;
    private final String label;

    CrmRankMetricEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取口径，取不到返回 null（由调用方决定回落还是报错） */
    public static CrmRankMetricEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(item -> item.code.equalsIgnoreCase(code.trim()))
                .findFirst()
                .orElse(null);
    }
}
