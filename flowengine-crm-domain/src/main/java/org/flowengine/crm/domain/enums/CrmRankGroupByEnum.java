package org.flowengine.crm.domain.enums;

import java.util.Arrays;

/**
 * 排行的分组维度。
 *
 * <p>20261031-chenweihua：原型《个人排名》与《部门排名》是两套图，
 * 区别只在「按人排」还是「按部门排」—— 数据源一样，只是聚合的层级不同，
 * 所以做成入参而不是两个端点：两个端点会各自漂移出一套筛选条件。
 */
public enum CrmRankGroupByEnum {

    /** 按人排 */
    PERSONAL("personal", "个人"),

    /** 按部门排 */
    DEPT("dept", "部门");

    private final String code;
    private final String label;

    CrmRankGroupByEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取维度，取不到返回 null（由调用方决定回落还是报错） */
    public static CrmRankGroupByEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(item -> item.code.equalsIgnoreCase(code.trim()))
                .findFirst()
                .orElse(null);
    }
}
