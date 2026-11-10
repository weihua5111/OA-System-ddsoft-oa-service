package org.flowengine.okr.domain.enums;

/**
 * OKR 报告的粒度类型。
 *
 * <p>四档是产品明确要求的范围：日报、周报、月报、复盘。与 fe_okr_checkin 的
 * {@link CheckinGranularityEnum} 不是一回事 —— 打卡记的是指标读数，报告记的是叙述性正文，
 * 两边各自演进，故本枚举不共用它的 code。
 *
 * <p>20261110-chenweihua：新增，配合 fe_okr_report。
 */
public enum ReportTypeEnum {

    DAY("day", "日报"),
    WEEK("week", "周报"),
    MONTH("month", "月报"),
    REVIEW("review", "复盘");

    private final String code;
    private final String label;

    ReportTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 按 code 找枚举，未知 code 兜底返回 {@link #DAY}，不抛异常。
     * 兜底理由同 RelationSourceTypeEnum#ofCode：读链路不因脏值整条 500，
     * 写入校验用 {@link #contains(String)}。
     */
    public static ReportTypeEnum ofCode(String code) {
        for (ReportTypeEnum e : values()) {
            if (e.code.equalsIgnoreCase(code)) {
                return e;
            }
        }
        return DAY;
    }

    /** 写入校验用：code 是否是受支持的报告类型。 */
    public static boolean contains(String code) {
        for (ReportTypeEnum e : values()) {
            if (e.code.equalsIgnoreCase(code)) {
                return true;
            }
        }
        return false;
    }
}
