package org.flowengine.form.application.formdata;

/**
 * 20261013-chenweihua: 表单数据的数据权限档位
 *
 * <p>🔴 <b>功能权限 ≠ 数据权限</b>：{@code @SaCheckPermission} 只回答「能否调用这个接口」，
 * 不回答「能看到哪些行」。本枚举管的是后者。</p>
 *
 * @author chenweihua
 */
public enum FormDataScopeEnum {

    /** 全部：不做任何行过滤 */
    ALL,

    /** 本部门 */
    DEPT,

    /** 本部门及下级 */
    DEPT_AND_CHILD,

    /** 仅本人 */
    SELF;

    /**
     * 按码值反解，<b>未知值降级为 DEPT 而不是抛异常</b>。
     *
     * <p>降级方向是安全的：取不到明确的"全部可见"意图时，按部门过滤（更严）。
     * 反过来降级到 ALL 会把一次配置错误变成全公司数据泄露。</p>
     */
    public static FormDataScopeEnum fromCode(String code) {
        if (code == null || code.isBlank()) {
            return DEPT;
        }
        String c = code.trim().toUpperCase();
        for (FormDataScopeEnum e : values()) {
            if (e.name().equals(c)) {
                return e;
            }
        }
        return DEPT;
    }
}
