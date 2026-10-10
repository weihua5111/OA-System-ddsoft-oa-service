package org.flowengine.okr.domain.enums;

/**
 * 承诺型 / 挑战型。
 * 20261010-chenweihua：方案 §4 M3 明确要求区分，二者评分口径不同。
 *
 * <p>承诺型（Committed）是「必须做到」，未达成本身就是问题；
 * 挑战型（Aspirational）是「跳一跳够得着」，做到 70% 已属优秀。
 * 若不区分，团队会系统性地把 KR 写成保守值 —— 因为达成率永远是 1.0 的人最安全，
 * 这正是 OKR 最该避免的退化。
 */
public enum KrTypeEnum {

    /** 承诺型：必须达成 */
    COMMITTED("committed", "承诺型"),
    /** 挑战型：鼓励突破，允许未达成 */
    ASPIRATIONAL("aspirational", "挑战型");

    private final String code;
    private final String label;

    KrTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 未知值按承诺型处理：默认要求更严，避免把承诺型误当挑战型而放松评分 */
    public static KrTypeEnum ofCode(String code) {
        for (KrTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return COMMITTED;
    }
}
