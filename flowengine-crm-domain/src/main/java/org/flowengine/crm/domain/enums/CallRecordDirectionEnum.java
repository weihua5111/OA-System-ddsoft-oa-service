package org.flowengine.crm.domain.enums;

/**
 * 通话方向（契约 §3.7）。
 * 20261026-chenweihua：呼入与呼出的统计口径不同（呼入算线索来源、呼出算跟进动作），
 * 方向存自由文本时按「inbound / outbound」两种写法都能存进去，
 * 统计时两套写法分别成列，报表上的呼入量凭空少一半，所以收口成枚举。
 */
public enum CallRecordDirectionEnum {

    /** 呼入 */
    IN("in", "呼入"),
    /** 呼出 */
    OUT("out", "呼出");

    private final String code;
    private final String label;

    CallRecordDirectionEnum(String code, String label) {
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
    public static CallRecordDirectionEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (CallRecordDirectionEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
