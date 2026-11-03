package org.flowengine.crm.domain.enums;

/**
 * 客户状态。
 * 20261026-chenweihua：code 与前端契约 §3.1 一致；label 仅用于后端报错提示，
 * 前端展示文案以 src/types/api/crms.ts 的枚举表为唯一来源，避免两端 label 漂移。
 */
public enum CustomerStatusEnum {

    /** 潜在客户 */
    POTENTIAL("potential", "潜在客户"),
    /** 跟进中 */
    FOLLOWING("following", "跟进中"),
    /** 成交客户 */
    ACTIVE("active", "成交客户"),
    /** 已流失 */
    LOST("lost", "已流失");

    private final String code;
    private final String label;

    CustomerStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static CustomerStatusEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (CustomerStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
