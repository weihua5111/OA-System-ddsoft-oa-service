package org.flowengine.domain.model.tenant.value;

/**
 * 租户状态值对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public enum TenantStatus {

    NORMAL("0", "正常"),
    SUSPENDED("1", "暂停"),
    EXPIRED("2", "过期");

    private final String code;
    private final String name;

    TenantStatus(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }

    public static TenantStatus fromCode(String code) {
        if (code == null) return NORMAL;
        for (TenantStatus s : values()) {
            if (s.code.equals(code)) return s;
        }
        return NORMAL;
    }
}
