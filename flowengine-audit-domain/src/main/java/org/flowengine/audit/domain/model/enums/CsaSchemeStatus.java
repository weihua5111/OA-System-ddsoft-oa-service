package org.flowengine.audit.domain.model.enums;

/**
 * CSA 方案状态：DRAFT 草稿 / IN_PROGRESS 进行中 / COMPLETED 已完成 / CLOSED 已关闭。
 */
public enum CsaSchemeStatus {

    DRAFT("DRAFT", "草稿"),
    IN_PROGRESS("IN_PROGRESS", "进行中"),
    COMPLETED("COMPLETED", "已完成"),
    CLOSED("CLOSED", "已关闭");

    private final String code;
    private final String label;

    CsaSchemeStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static CsaSchemeStatus fromCode(String code) {
        for (CsaSchemeStatus item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
