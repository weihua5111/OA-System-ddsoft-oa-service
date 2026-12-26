package org.flowengine.audit.domain.model.enums;

/**
 * CSA 自评任务状态：DRAFT 待填报 / SUBMITTED 已提交 / REVIEWED 已复核 / RETURNED 退回修改。
 */
public enum CsaTaskStatus {

    DRAFT("DRAFT", "待填报"),
    SUBMITTED("SUBMITTED", "已提交"),
    REVIEWED("REVIEWED", "已复核"),
    RETURNED("RETURNED", "退回修改");

    private final String code;
    private final String label;

    CsaTaskStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static CsaTaskStatus fromCode(String code) {
        for (CsaTaskStatus item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
