package org.flowengine.hr.application.core.support;

import org.flowengine.hr.domain.core.entity.HrSalaryHistory;

import java.math.BigDecimal;
import java.util.List;

/**
 * 薪资沿革取值工具（生效联动调薪判定/留痕前值基数）。
 * 20261117-chenweihua：与前端 hr-effects.ts latestSalaryOf 同口径 ——
 * 排除 sourceDoc='绩效建议'（建议行只是建议投影非定薪真源，P3-T9 审查 C1），
 * 按生效日期取最新一条（仓储 selectByUserId 已按 effect_date+id 升序），无记录回退 0。
 */
public final class HrSalaries {

    /** 绩效建议来源标识（非定薪真源，不参与最新薪资判定） */
    public static final String SOURCE_PERF_SUGGESTION = "绩效建议";

    private HrSalaries() {
    }

    /** 最新定薪（元/月）；无记录返回 0 */
    public static BigDecimal latestSalary(List<HrSalaryHistory> histories) {
        if (histories == null || histories.isEmpty()) {
            return BigDecimal.ZERO;
        }
        for (int i = histories.size() - 1; i >= 0; i--) {
            HrSalaryHistory h = histories.get(i);
            if (SOURCE_PERF_SUGGESTION.equals(h.getSourceDoc())) {
                continue;
            }
            return h.getSalary() != null ? h.getSalary() : BigDecimal.ZERO;
        }
        return BigDecimal.ZERO;
    }
}