package org.flowengine.community.domain.model.oa.project.value;

/**
 * 紧急程度枚举
 */
public enum EmergencyLevel {
    LOW("0", "低"),
    MEDIUM("1", "中"),
    HIGH("2", "高"),
    URGENT("3", "紧急");

    private final String code;
    private final String desc;

    EmergencyLevel(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() { return code; }
    public String getDesc() { return desc; }
}
