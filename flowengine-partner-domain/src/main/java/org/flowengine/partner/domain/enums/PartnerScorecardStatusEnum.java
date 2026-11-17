package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 记分卡评估流程状态（契约 05 卷 §5.3 / 附录 A.100.10，performance.ts ScorecardStatus）。
 * 20261116-chenweihua：scoring 评分中 → reviewing 待复核 → published 已发布；
 * 复核通过仍停 reviewing（带 reviewedAt），发布才置 published；复核打回回 scoring。
 */
@Getter
public enum PartnerScorecardStatusEnum {

    SCORING("scoring", "评分中"),
    REVIEWING("reviewing", "待复核"),
    PUBLISHED("published", "已发布");

    private final String code;
    private final String label;

    PartnerScorecardStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerScorecardStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerScorecardStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 状态中文文案（错误消息「当前状态「{状态}」…」用）；未知 code 原样返回 */
    public static String labelOf(String code) {
        PartnerScorecardStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}
