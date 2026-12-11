package org.flowengine.domain.model.role.value;

/**
 * 数据权限范围值对象
 *
 */
public enum DataScope {

    ALL("1", "全部数据权限"),
    CUSTOM("2", "自定义数据权限"),
    DEPT("3", "本部门数据权限"),
    DEPT_AND_CHILDREN("4", "本部门及以下数据权限"),
    SELF("5", "仅本人数据权限"),
    DEPT_OR_SELF("6", "部门及以下或本人数据权限");

    private final String code;
    private final String name;

    DataScope(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() { return code; }
    public String getName() { return name; }

    /**
     * 按码值解析；空值与未知码一律返回 {@code null}，由调用方按「未配置」处理。
     *
     * <p><b>不要退回「未知即 ALL」</b>：原实现对 null 和无法识别的码都返回 ALL，
     * 等于把「角色数据范围配错了」解释成「该角色能看全部数据」——
     * 一个脏值或一次码表变更就会静默放开全量权限，而且没有任何日志。
     * 这里与拦截器侧 {@code DataScopeType.findCode} 保持同一口径（未知返回 null），
     * 避免同一个 sys_role.data_scope 在两套实现里被解释成相反的宽严。
     *
     * <p>返回 null 是安全的：本枚举的全部消费点都是 {@code ==} 比较
     * （{@code Role.validateDataScope} 与仓储装配），枚举 {@code ==} 对 null 不会 NPE。
     */
    public static DataScope fromCode(String code) {
        if (code == null || code.isBlank()) return null;
        for (DataScope d : values()) {
            if (d.code.equals(code)) return d;
        }
        return null;
    }
}
