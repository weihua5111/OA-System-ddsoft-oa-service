package org.flowengine.crm.domain.enums;

import java.util.Arrays;

/**
 * 销售排名的排名口径。
 * 20261026-chenweihua：排名页可以按成交额、按单量、按新增客户数排 ——
 * 三种口径的差别只在「按哪个数排序」，数据和金额列始终都在，
 * 所以口径做成枚举而不是三个独立端点：三个端点会各自漂移出一套筛选条件。
 */
public enum CrmRankDimensionEnum {

    /** 按成交额排 */
    AMOUNT("amount", "成交额"),
    /** 按订单数排 */
    COUNT("count", "订单数"),
    /** 按新增客户数排 */
    CUSTOMER("customer", "新增客户数");

    private final String code;
    private final String label;

    CrmRankDimensionEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取口径，取不到返回 null（由调用方决定回落还是报错） */
    public static CrmRankDimensionEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(item -> item.code.equalsIgnoreCase(code.trim()))
                .findFirst()
                .orElse(null);
    }
}
