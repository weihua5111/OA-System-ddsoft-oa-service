package org.flowengine.crm.domain.enums;

/**
 * 通话接通状态（契约 §3.7）。
 * 20261026-chenweihua：接通与否直接决定这条通话算不算有效跟进，
 * 用自由文本存会出现「已接通 / 已接听 / connected」三种写法，
 * 有效跟进率按枚举统计会漏掉一半，所以收口成枚举。
 */
public enum CallRecordStatusEnum {

    /** 已接通 */
    CONNECTED("connected", "已接通"),
    /** 未接通 */
    NO_ANSWER("no_answer", "未接通");

    private final String code;
    private final String label;

    CallRecordStatusEnum(String code, String label) {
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
    public static CallRecordStatusEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (CallRecordStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
