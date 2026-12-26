package org.flowengine.audit.domain.model.enums;

/**
 * 控制有效性结论（设计/运行两轴共用同一取值域）。
 * NONE 表示尚未测试；EFFECTIVE 有效 / PARTIAL 部分有效 / INEFFECTIVE 无效。
 */
public enum Effectiveness {

    NONE("NONE", "未测试"),
    EFFECTIVE("EFFECTIVE", "有效"),
    PARTIAL("PARTIAL", "部分有效"),
    INEFFECTIVE("INEFFECTIVE", "无效");

    private final String code;

    private final String label;

    Effectiveness(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static boolean isValid(String code) {
        for (Effectiveness item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }
}