package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.entity.StdHandbookItem;
import org.flowengine.audit.domain.model.enums.StdHandbookStatus;
import org.flowengine.common.core.exception.ServiceException;

import java.util.ArrayList;
import java.util.List;

/**
 * R-HB-001 / R-HB-003 / R-HB-005：手册条目发布前置校验、引用保护与发布后不可变守卫。
 *
 * <p>R-HB-001：发布前必须同时具备「内控合规要求」与「对应风险分类」，否则阻断并列出缺失项；
 * R-HB-003：被外部引用的条目不可物理删除，只能废止；
 * R-HB-005：手册发布后条目全量快照不可变，不可再修改。
 */
public final class HandbookPublishRule {

    public static final String MISSING_REQUIREMENT = "内控合规要求";

    public static final String MISSING_RISK = "对应风险分类";

    private HandbookPublishRule() {
    }

    /** 返回条目缺失的必备项标签清单（空表示可发布）。 */
    public static List<String> missingReasons(StdHandbookItem item) {
        List<String> reasons = new ArrayList<>();
        if (isBlank(item.getRequirementText())) {
            reasons.add(MISSING_REQUIREMENT);
        }
        if (isBlank(item.getRiskCategoryText())) {
            reasons.add(MISSING_RISK);
        }
        return reasons;
    }

    public static boolean isPublishable(StdHandbookItem item) {
        return missingReasons(item).isEmpty();
    }

    /** 发布后条目不可改；草稿 / 审核中 / 废止状态允许修订。 */
    public static void assertEditable(String status) {
        if (StdHandbookStatus.PUBLISHED.getCode().equals(status)) {
            throw new ServiceException("AUD-STD-409 已发布的手册条目不可修改，请先创建下一版草稿", 409);
        }
    }

    public static boolean isPublished(String status) {
        return StdHandbookStatus.PUBLISHED.getCode().equals(status);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
