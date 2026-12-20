package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;

import java.time.LocalDate;
import java.util.Set;

/**
 * 维保计划规则。为什么校验 unit 与 basis：CALENDAR 计划没有间隔无法排程，
 * 而「依据」是法规/分析等文字维度，混进 interval_value 会让排程计算失真。
 */
public final class MaintPlanPolicy {

    private static final Set<String> TRIGGERS = Set.of("CALENDAR", "METER", "CONDITION", "COMBO");
    private static final Set<String> BASES = Set.of("MANUAL", "REGULATION", "ANALYSIS", "HISTORY");
    private static final Set<String> STATUSES = Set.of("ACTIVE", "INACTIVE");
    private static final Set<String> DAY_UNITS = Set.of("DAY", "WEEK", "MONTH", "YEAR");

    private MaintPlanPolicy() {
    }

    public static String assertTrigger(String triggerType) {
        if (triggerType == null || !TRIGGERS.contains(triggerType)) {
            throw new ServiceException("[ASSET_004] 触发类型只能是 CALENDAR/METER/CONDITION/COMBO");
        }
        return triggerType;
    }

    public static String assertBasis(String basis) {
        if (basis == null || basis.isBlank()) {
            return null;
        }
        if (!BASES.contains(basis)) {
            throw new ServiceException("[ASSET_004] 依据只能是 MANUAL/REGULATION/ANALYSIS/HISTORY");
        }
        return basis;
    }

    public static void assertInterval(Integer value, String unit, String triggerType) {
        if ("CONDITION".equals(triggerType)) {
            return;
        }
        if (value == null || value <= 0) {
            throw new ServiceException("[ASSET_004] 触发间隔必须为正数");
        }
        if (unit == null || unit.isBlank()) {
            throw new ServiceException("[ASSET_004] 触发间隔单位不能为空");
        }
    }

    public static String assertStatus(String status) {
        if (status == null || !STATUSES.contains(status)) {
            throw new ServiceException("[ASSET_004] 维保计划状态只能是 ACTIVE/INACTIVE");
        }
        return status;
    }

    /** 日历型按间隔顺延，其他触发类型需要人工/传感器确认，不自动推算到期日 */
    public static LocalDate nextDue(LocalDate from, Integer value, String unit, String triggerType) {
        if (!"CALENDAR".equals(triggerType) && !"COMBO".equals(triggerType)) {
            return null;
        }
        LocalDate base = from == null ? LocalDate.now() : from;
        if (value == null || value <= 0 || unit == null || !DAY_UNITS.contains(unit)) {
            return null;
        }
        return switch (unit) {
            case "DAY" -> base.plusDays(value);
            case "WEEK" -> base.plusWeeks(value);
            case "MONTH" -> base.plusMonths(value);
            default -> base.plusYears(value);
        };
    }
}
