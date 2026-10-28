package org.flowengine.crm.domain.enums;

import java.util.Arrays;

/**
 * CRM 工作报告状态。
 * 20261026-chenweihua：报告提交后由上级「已阅」，
 * 已阅态不可再改内容，否则上级批阅过的内容被悄悄改掉，批阅就失去意义。
 */
public enum WorkReportStatusEnum {

    /** 已提交 */
    SUBMITTED("submitted", "已提交"),
    /** 已阅 */
    READ("read", "已阅");

    private final String code;
    private final String label;

    WorkReportStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static WorkReportStatusEnum ofCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
