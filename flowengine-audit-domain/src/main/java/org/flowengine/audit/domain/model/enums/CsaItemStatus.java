package org.flowengine.audit.domain.model.enums;

/**
 * CSA 缺陷候选状态：PENDING_DEFICIENCY 待转化 / CONVERTED 已转化 / CLOSED 已关闭。
 */
public enum CsaItemStatus {

    PENDING_DEFICIENCY("PENDING_DEFICIENCY", "待转化"),
    CONVERTED("CONVERTED", "已转化"),
    CLOSED("CLOSED", "已关闭");

    private final String code;
    private final String label;

    CsaItemStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static CsaItemStatus fromCode(String code) {
        for (CsaItemStatus item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
