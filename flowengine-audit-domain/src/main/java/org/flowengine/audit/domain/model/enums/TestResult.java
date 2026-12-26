package org.flowengine.audit.domain.model.enums;

/**
 * 样本 / 步骤测试结果：PASS 通过 / DEVIATION 偏差 / NA 不适用。
 */
public enum TestResult {

    PASS("PASS", "通过"),
    DEVIATION("DEVIATION", "偏差"),
    NA("NA", "不适用");

    private final String code;
    private final String label;

    TestResult(String code, String label) {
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
        for (TestResult item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }
}
