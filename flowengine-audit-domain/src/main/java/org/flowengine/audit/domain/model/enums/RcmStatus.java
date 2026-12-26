package org.flowengine.audit.domain.model.enums;

/**
 * RCM 版本状态：DRAFT → REVIEWING → APPROVED → PUBLISHED → ARCHIVED。
 * 发布后生成不可变版本快照，修订必须走新版本（version_no + 1）。
 */
public enum RcmStatus {

    DRAFT("DRAFT", "编制中"),
    REVIEWING("REVIEWING", "评审中"),
    APPROVED("APPROVED", "已批准"),
    PUBLISHED("PUBLISHED", "已发布"),
    ARCHIVED("ARCHIVED", "已归档");

    private final String code;

    private final String label;

    RcmStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static RcmStatus fromCode(String code) {
        for (RcmStatus item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}