package org.flowengine.hr.application.core.support;

import java.math.BigDecimal;

/**
 * 人事留痕掩码工具（写入侧掩码，R49 口径）。
 * 20261117-chenweihua：薪资金额掩码用固定串「****」而非按位打星 —— 保留位数/量级仍可被
 * 无 SALARY_VIEW 者推断薪资区间（前端 demo/logic.ts maskSalary 同口径：空值保持空串，
 * 非空一律「****」，0 也算有值）。台账/时间线对 CHANGELOG_VIEW 持有者可见而 SALARY_VIEW
 * 未必持有，前后值必须在写入侧即掩码，杜绝二次泄露。
 */
public final class HrMasks {

    private HrMasks() {
    }

    /** 薪资掩码：null → 空串；其余（含 0）→ 固定「****」 */
    public static String salary(BigDecimal value) {
        return value == null ? "" : "****";
    }
}