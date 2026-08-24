package org.flowengine.domain.model.tenant.value;

/**
 * 租户套餐值对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public enum TenantPlan {

    BASIC("basic", "基础版"),
    STANDARD("standard", "标准版"),
    PROFESSIONAL("professional", "专业版"),
    ENTERPRISE("enterprise", "企业版");

    private final String code;
    private final String name;

    TenantPlan(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }

    public static TenantPlan fromCode(String code) {
        if (code == null) return BASIC;
        for (TenantPlan p : values()) {
            if (p.code.equals(code)) return p;
        }
        return BASIC;
    }
}
