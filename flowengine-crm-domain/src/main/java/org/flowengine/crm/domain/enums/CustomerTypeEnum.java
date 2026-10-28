package org.flowengine.crm.domain.enums;

/**
 * 客户类型。
 * 20261026-chenweihua：code 与前端契约 §3.1 一一对应，中文 label 放在后端只为报错提示更贴近业务，
 * 列表页展示用的 label 由前端维护。
 */
public enum CustomerTypeEnum {

    /** 企业客户 */
    ENTERPRISE("enterprise", "企业客户"),
    /** 个人客户 */
    INDIVIDUAL("individual", "个人客户");

    private final String code;
    private final String label;

    CustomerTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是兜底还是报错） */
    public static CustomerTypeEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (CustomerTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
