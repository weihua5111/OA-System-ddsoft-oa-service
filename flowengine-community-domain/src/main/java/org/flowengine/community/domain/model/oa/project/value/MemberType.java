package org.flowengine.community.domain.model.oa.project.value;

/**
 * 成员类型枚举
 */
public enum MemberType {
    OWNER("owner", "所有者"),
    ADMIN("admin", "管理员"),
    MEMBER("member", "成员"),
    VIEWER("viewer", "观察者");

    private final String code;
    private final String desc;

    MemberType(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() { return code; }
    public String getDesc() { return desc; }
}
