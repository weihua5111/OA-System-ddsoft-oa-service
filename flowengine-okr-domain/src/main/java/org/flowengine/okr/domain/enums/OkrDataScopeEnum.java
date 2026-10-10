package org.flowengine.okr.domain.enums;

/**
 * OKR 数据权限范围（方案 §4 M10「自建 sys_dept 数据权限」）。
 *
 * <p>20261010-chenweihua：与 reservation 域的 DataScopeEnum 同构但<b>刻意不共用</b>。
 * 抽到 common 会让两个业务域的数据权限口径被强行绑定——reservation 要加一种
 * 「仅本服务相关」的模式时，OKR 会被迫理解一个与它无关的概念。
 * 各域自持枚举、按同一套语义实现，是更松的耦合。
 *
 * <p>与 reservation 的关键差异：OKR <b>没有</b> SERVICE 这种「仅本人相关」的兜底档位。
 * 原因见 {@link #DEPT} 的注释。
 */
public enum OkrDataScopeEnum {

    /** 全公司可见：用于公开墙、公司级看板 */
    ALL("ALL", "全公司可见"),

    /**
     * 本部门及全部下级可见。
     *
     * <p>20261010-chenweihua：这是<b>默认档位，也是解析失败时的兜底档位</b>。
     * 为什么兜底选它而不是选更严的「仅本人」：OKR 的可见性语义天然是团队级的——
     * 一个部门的月度目标如果只有负责人自己看得到，这个功能就没有存在意义了，
     * 而目标墙上写着「团队目标」却点不进去会让人觉得系统坏了。
     * 取「本部门及下级」既保住了团队协作的语义，又拦住了跨部门窥视。
     */
    DEPT("DEPT", "本部门及下级"),

    /** 仅本人负责的 O/KR 可见：用于个人目标清单 */
    SELF("SELF", "仅本人");

    private final String code;
    private final String label;

    OkrDataScopeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 未知码一律回落 DEPT（本部门及下级），理由见 {@link #DEPT} */
    public static OkrDataScopeEnum ofCode(String code) {
        for (OkrDataScopeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return DEPT;
    }
}
