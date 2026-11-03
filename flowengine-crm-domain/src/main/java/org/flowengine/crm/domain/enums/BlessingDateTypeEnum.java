package org.flowengine.crm.domain.enums;

/**
 * 节日日期类型（BP-07）。
 *
 * <p>20261102-chenweihua：原型《新增节假日》面板的日期分公历 / 农历两套，
 * 农历是「正月…腊月」+「初一…三十」两级。
 *
 * <p>库里拆成 date_month + date_day 两列存：公历是「月 / 日」，
 * 农历是「农历月 / 农历日」（正月 = 1 … 腊月 = 12），
 * 两者形状一致才能共用一列，不需要额外的 calendar_type 列来区分两种语义。
 */
public enum BlessingDateTypeEnum {

    /** 公历 */
    SOLAR("solar", "公历"),
    /** 农历 */
    LUNAR("lunar", "农历");

    private final String code;
    private final String label;

    BlessingDateTypeEnum(String code, String label) {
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
    public static BlessingDateTypeEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (BlessingDateTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
