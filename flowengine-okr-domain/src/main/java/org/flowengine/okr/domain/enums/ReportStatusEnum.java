package org.flowengine.okr.domain.enums;

/**
 * OKR 报告的提交状态。
 *
 * <p>取值与 fe_okr_review.status 完全同口径（draft / submitted），前端一处枚举两处可用。
 * 只有 draft 能被 {@code submit} 推进，submitted 是终态，改内容不影响状态。
 *
 * <p>20261110-chenweihua：新增，配合 fe_okr_report。
 */
public enum ReportStatusEnum {

    DRAFT("draft", "草稿"),
    SUBMITTED("submitted", "已提交");

    private final String code;
    private final String label;

    ReportStatusEnum(String code, String label) {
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
     * 按 code 找枚举，未知 code 兜底返回 {@link #DRAFT}，不抛异常。
     * 兜底成草稿是安全方向：脏值最多多一次「提交」动作，不会把未完成的内容当成已汇报。
     */
    public static ReportStatusEnum ofCode(String code) {
        for (ReportStatusEnum e : values()) {
            if (e.code.equalsIgnoreCase(code)) {
                return e;
            }
        }
        return DRAFT;
    }

    /** 写入校验用：code 是否是受支持的状态。 */
    public static boolean contains(String code) {
        for (ReportStatusEnum e : values()) {
            if (e.code.equalsIgnoreCase(code)) {
                return true;
            }
        }
        return false;
    }
}
