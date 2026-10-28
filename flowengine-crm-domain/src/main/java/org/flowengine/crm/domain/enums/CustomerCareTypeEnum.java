package org.flowengine.crm.domain.enums;

/**
 * 客户关怀类型。
 * 20261026-chenweihua：生日与节日的过期判定口径不同 ——
 * 生日按月日推算且每年重复，节日按固定日期推算，
 * 所以「生日已过即过期」的判定只对生日类型生效，节日不能套用同一条规则。
 */
public enum CustomerCareTypeEnum {

    /** 生日：过期判定按月日推算 */
    BIRTHDAY("birthday", "生日"),
    /** 节假日 */
    HOLIDAY("holiday", "节假日");

    private final String code;
    private final String label;

    CustomerCareTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是忽略） */
    public static CustomerCareTypeEnum ofCode(String code) {
        for (CustomerCareTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
