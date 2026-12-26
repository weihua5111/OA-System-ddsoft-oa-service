package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.enums.DeficiencyLevel;
import org.flowengine.common.core.exception.ServiceException;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 缺陷整改时限规则（R-DEF-002）：一般 90 天 / 重要 180 天 / 重大 360 天；期限届满未整改即超期。
 */
public final class DeficiencyDeadlineRule {

    public static final int GENERAL_DAYS = 90;

    public static final int IMPORTANT_DAYS = 180;

    public static final int MAJOR_DAYS = 360;

    private DeficiencyDeadlineRule() {
    }

    public static int daysByLevel(String levelCode) {
        DeficiencyLevel level = DeficiencyLevel.fromCode(levelCode);
        if (level == null) {
            throw new ServiceException("AUD-DEF-400 非法缺陷等级：" + levelCode, 400);
        }
        return switch (level) {
            case GENERAL -> GENERAL_DAYS;
            case IMPORTANT -> IMPORTANT_DAYS;
            case MAJOR -> MAJOR_DAYS;
        };
    }

    public static LocalDate deadline(String levelCode, LocalDateTime certifiedAt) {
        LocalDateTime base = certifiedAt == null ? LocalDateTime.now() : certifiedAt;
        return base.toLocalDate().plusDays(daysByLevel(levelCode));
    }

    public static boolean isOverdue(LocalDate deadline, LocalDateTime now) {
        if (deadline == null) {
            return false;
        }
        LocalDateTime reference = now == null ? LocalDateTime.now() : now;
        return reference.toLocalDate().isAfter(deadline);
    }
}
