package org.flowengine.okr.domain.enums;

/**
 * 评分档位。
 * 20261010-chenweihua：方案 §4 M6「三档达成」。
 *
 * <p>阈值 0.7 / 0.4 是业务定稿（方案 §4 M6），不是随意取的：
 * OKR 的常规预期是「做到 70% 即为达成」，100% 反而说明目标定低了。
 * 阈值集中在此处，避免评分表、看板、导出三处各写一遍数字。
 */
public enum ScoreLevelEnum {

    /** 达标（≥0.7） */
    EXCELLENT("excellent", "达标"),
    /** 基本达标（0.4 ~ 0.7） */
    GOOD("good", "基本达标"),
    /** 未达标（<0.4） */
    POOR("poor", "未达标");

    private final String code;
    private final String label;

    ScoreLevelEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static ScoreLevelEnum ofCode(String code) {
        for (ScoreLevelEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return POOR;
    }
}
