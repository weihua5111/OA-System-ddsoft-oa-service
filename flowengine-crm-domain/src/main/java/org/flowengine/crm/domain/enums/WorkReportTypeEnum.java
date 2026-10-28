package org.flowengine.crm.domain.enums;

import java.util.Arrays;

/**
 * CRM 工作报告类型。
 * 20261026-chenweihua：日报 / 周报 / 月报对应三种不同的周期长度，
 * 报告列表要按周期分组展示，所以类型与周期起止一起在服务层做一致性校验。
 */
public enum WorkReportTypeEnum {

    /** 日报 */
    DAILY("daily", "日报"),
    /** 周报 */
    WEEKLY("weekly", "周报"),
    /** 月报 */
    MONTHLY("monthly", "月报");

    private final String code;
    private final String label;

    WorkReportTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static WorkReportTypeEnum ofCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
