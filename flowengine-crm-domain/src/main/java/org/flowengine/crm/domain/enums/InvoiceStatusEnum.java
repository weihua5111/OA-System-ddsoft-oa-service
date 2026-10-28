package org.flowengine.crm.domain.enums;

/**
 * 发票状态。
 * 20261026-chenweihua：只保留「已开具 / 已作废」两态（契约 §3.7）——
 * 发票一旦开具只能作废不能删除，作废态与开具态区分开才能统计出真实开票金额。
 */
public enum InvoiceStatusEnum {

    /** 已开具 */
    ISSUED("issued", "已开具"),
    /** 已作废 */
    VOIDED("voided", "已作废");

    private final String code;
    private final String label;

    InvoiceStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，取不到返回 null */
    public static InvoiceStatusEnum ofCode(String code) {
        for (InvoiceStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
