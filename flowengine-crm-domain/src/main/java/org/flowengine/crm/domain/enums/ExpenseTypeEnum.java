package org.flowengine.crm.domain.enums;

/**
 * 费用类型。
 * 20261026-chenweihua：取值来自契约 §3.7，费用类型决定是否可报销与报销上限口径。
 */
public enum ExpenseTypeEnum {

    /** 差旅 */
    TRAVEL("travel", "差旅"),
    /** 招待 */
    ENTERTAIN("entertain", "招待"),
    /** 交通 */
    TRANSPORT("transport", "交通"),
    /** 礼品 */
    GIFT("gift", "礼品"),
    /** 其它 */
    OTHER("other", "其它");

    private final String code;
    private final String label;

    ExpenseTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，取不到返回 null */
    public static ExpenseTypeEnum ofCode(String code) {
        for (ExpenseTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
