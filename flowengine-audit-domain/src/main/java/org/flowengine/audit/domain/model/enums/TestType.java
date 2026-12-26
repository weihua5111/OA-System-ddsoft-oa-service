package org.flowengine.audit.domain.model.enums;

/**
 * 控制测试类型：WALKTHROUGH 穿行 / DESIGN 设计 / OPERATING 运行 / ITGC 信息技术一般控制。
 */
public enum TestType {

    WALKTHROUGH("WALKTHROUGH", "穿行测试"),
    DESIGN("DESIGN", "设计测试"),
    OPERATING("OPERATING", "运行测试"),
    ITGC("ITGC", "ITGC 测试");

    private final String code;
    private final String label;

    TestType(String code, String label) {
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
        for (TestType item : values()) {
            if (item.code.equals(code)) {
                return true;
            }
        }
        return false;
    }
}
