package org.flowengine.okr.domain.enums;

/**
 * 目标 O 状态。
 * 20261010-chenweihua：方案 §4 M2「放弃必填原因」。
 *
 * <p>abandoned 是独立状态而非 deleted：放弃的目标要留在对齐树里当「曾经做过」的证据，
 * 删掉会让「这个季度到底有没有这个方向」变成无据可查。
 */
public enum ObjectiveStatusEnum {

    /** 草稿 */
    DRAFT("draft", "草稿"),
    /** 已生效 */
    ACTIVE("active", "进行中"),
    /** 已完成 */
    COMPLETED("completed", "已完成"),
    /** 已放弃（必填原因） */
    ABANDONED("abandoned", "已放弃");

    private final String code;
    private final String label;

    ObjectiveStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static ObjectiveStatusEnum ofCode(String code) {
        for (ObjectiveStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return DRAFT;
    }

    /** 放弃态属于终态，不允许再流转回进行中 */
    public boolean isTerminal() {
        return this == COMPLETED || this == ABANDONED;
    }
}
