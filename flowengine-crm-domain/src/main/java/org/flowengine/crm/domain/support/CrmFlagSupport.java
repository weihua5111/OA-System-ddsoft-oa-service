package org.flowengine.crm.domain.support;

/**
 * 标志位（char(1) 的 '0' / '1'）与布尔值的换算。
 *
 * 20261026-chenweihua：接口层对外一律用 boolean（契约「标志位 JSON 一律 boolean」），
 * 库里存的是 char(1) 的 '0' / '1'，中间这层换算必须集中在一个地方 ——
 * 各处各写一遍 `value ? "1" : "0"` 迟早有一处写成 `value ? "0" : "1"`，
 * 症状是「重点客户」筛选返回 0 行，但没有任何报错。
 */
public final class CrmFlagSupport {

    /** 开启 */
    public static final String FLAG_ON = "1";

    /** 关闭 */
    public static final String FLAG_OFF = "0";

    private CrmFlagSupport() {
    }

    /**
     * 布尔转 char(1)，null 表示「本次不设置」。
     *
     * @param value 布尔值，可为 null
     * @return '1' / '0' / null
     */
    public static String toFlag(Boolean value) {
        if (value == null) {
            return null;
        }
        return value ? FLAG_ON : FLAG_OFF;
    }

    /**
     * 布尔转 char(1)，null 时取默认值。
     *
     * @param value        布尔值，可为 null
     * @param defaultValue 值为 null 时使用的默认标记
     * @return '1' / '0'
     */
    public static String toFlag(Boolean value, String defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        return value ? FLAG_ON : FLAG_OFF;
    }

    /**
     * char(1) 转布尔：'1' 视为 true，其余（含 null）视为 false。
     *
     * @param flag 标志位
     * @return 布尔值
     */
    public static boolean isOn(String flag) {
        return FLAG_ON.equals(flag);
    }
}
