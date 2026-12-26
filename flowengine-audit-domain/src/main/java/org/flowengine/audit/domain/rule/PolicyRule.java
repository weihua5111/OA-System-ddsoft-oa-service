package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.entity.PolicyDoc;
import org.flowengine.audit.domain.model.enums.PolicyStatus;

import java.time.LocalDate;

/**
 * 制度有效性与到期提醒规则：现行制度在到期日当天或之前 N 天内视为「即将到期」，到期日早于今天视为「已过期」。
 * 提醒窗口默认 30 天。
 */
public final class PolicyRule {

    /** 制度到期提醒窗口（天）。 */
    public static final int REMIND_DAYS = 30;

    private PolicyRule() {
    }

    /** 是否已过期：到期日早于今天。 */
    public static boolean isExpired(LocalDate expireDate, LocalDate today) {
        return expireDate != null && expireDate.isBefore(today);
    }

    /** 是否在未来 N 天内到期（含今天，不含已过期）。 */
    public static boolean isExpiringWithin(LocalDate expireDate, LocalDate today, int days) {
        if (expireDate == null || expireDate.isBefore(today)) {
            return false;
        }
        return !expireDate.isAfter(today.plusDays(days));
    }

    /** 是否需要到期提醒：现行状态且（已过期 或 N 天内到期）。 */
    public static boolean needsReminder(PolicyDoc policy, LocalDate today, int days) {
        if (policy == null || !PolicyStatus.EFFECTIVE.getCode().equals(policy.getStatus())) {
            return false;
        }
        LocalDate expireDate = policy.getExpireDate();
        return isExpired(expireDate, today) || isExpiringWithin(expireDate, today, days);
    }
}
