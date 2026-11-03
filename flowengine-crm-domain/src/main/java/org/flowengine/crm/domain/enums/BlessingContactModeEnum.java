package org.flowengine.crm.domain.enums;

/**
 * 自动祝福的联系人口径（BP-07）。
 *
 * <p>20261102-chenweihua：原型《自动祝福功能设置》的「客户联系人」只有两档 ——
 * 首要联系人 / 全部联系人。
 */
public enum BlessingContactModeEnum {

    /** 首要联系人 */
    PRIMARY("primary", "首要联系人"),
    /** 全部联系人 */
    ALL("all", "全部联系人");

    private final String code;
    private final String label;

    BlessingContactModeEnum(String code, String label) {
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
    public static BlessingContactModeEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (BlessingContactModeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
