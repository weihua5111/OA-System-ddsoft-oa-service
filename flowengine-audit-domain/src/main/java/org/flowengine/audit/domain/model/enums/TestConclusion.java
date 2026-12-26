package org.flowengine.audit.domain.model.enums;

/**
 * 控制测试结论：EFFECTIVE 有效 / PARTIAL 部分有效 / INEFFECTIVE 无效 / NA 不适用。
 */
public enum TestConclusion {

    EFFECTIVE("EFFECTIVE", "有效"),
    PARTIAL("PARTIAL", "部分有效"),
    INEFFECTIVE("INEFFECTIVE", "无效"),
    NA("NA", "不适用");

    private final String code;
    private final String label;

    TestConclusion(String code, String label) {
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
        for (TestConclusion item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }
}
