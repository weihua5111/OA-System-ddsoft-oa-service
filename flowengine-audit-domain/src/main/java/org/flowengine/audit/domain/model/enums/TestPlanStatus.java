package org.flowengine.audit.domain.model.enums;

/**
 * 控制测试计划状态：DRAFT 计划 / EXECUTING 执行中 / SUBMITTED 已提交 / REVIEWED 已复核。
 */
public enum TestPlanStatus {

    DRAFT("DRAFT", "计划"),
    EXECUTING("EXECUTING", "执行中"),
    SUBMITTED("SUBMITTED", "已提交"),
    REVIEWED("REVIEWED", "已复核");

    private final String code;
    private final String label;

    TestPlanStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static TestPlanStatus fromCode(String code) {
        for (TestPlanStatus item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
