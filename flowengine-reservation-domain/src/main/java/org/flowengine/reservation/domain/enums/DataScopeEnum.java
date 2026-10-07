package org.flowengine.reservation.domain.enums;

/**
 * 数据权限范围枚举
 * 20261007-chenweihua：依据功能方案 §6.2 定义，服务级配置，三种模式。
 *
 * <p>为什么放在领域层枚举而不是散在 SQL 里：数据权限要在查询层统一注入过滤条件，
 * 三种模式的判定口径必须只有一处，否则「台账看不到别人的单」这类越权会从
 * 某个漏写过滤的查询里漏出去。
 */
public enum DataScopeEnum {

    /** 全公司可见：不限部门 */
    ALL("ALL", "全公司可见"),
    /** 本部门及下级可见 */
    DEPT("DEPT", "本部门及下级"),
    /** 仅本服务相关：申请人、受约人、派单人三者之一即可见 */
    SERVICE("SERVICE", "仅本服务相关");

    private final String code;
    private final String label;

    DataScopeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 配置缺失时按最严的 SERVICE 处理，宁可少看不可越权 */
    public static DataScopeEnum ofCode(String code) {
        for (DataScopeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return SERVICE;
    }
}