package org.flowengine.crm.domain.enums;

import java.util.Arrays;

/**
 * CRM 工单类型。
 * 20261026-chenweihua：类型只有三个且长期稳定，放枚举里做白名单校验，
 * 避免历史脏数据（比如前端拼错的 "aftersale"）混进列表导致统计口径分裂。
 */
public enum WorkOrderTypeEnum {

    /** 普通工单 */
    NORMAL("normal", "普通工单"),
    /** 售后工单 */
    AFTER_SALE("after_sale", "售后工单"),
    /** 维修工单 */
    REPAIR("repair", "维修工单");

    private final String code;
    private final String label;

    WorkOrderTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static WorkOrderTypeEnum ofCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
