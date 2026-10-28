package org.flowengine.crm.domain.enums;

/**
 * 客户星级。
 * 20261026-chenweihua：星级用整数 1~5 而非字符串，库列本身是 integer，
 * 用枚举兜住取值范围可避免前端漏传时写入 0 或 7 这类越界值污染星级筛选。
 */
public enum CustomerLevelEnum {

    LEVEL_1(1, "一星"),
    LEVEL_2(2, "二星"),
    LEVEL_3(3, "三星"),
    LEVEL_4(4, "四星"),
    LEVEL_5(5, "五星");

    private final int code;
    private final String label;

    CustomerLevelEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 取值是否落在 1~5 区间 */
    public static boolean isValid(Integer code) {
        if (code == null) {
            return false;
        }
        return code >= LEVEL_1.code && code <= LEVEL_5.code;
    }
}
