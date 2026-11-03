package org.flowengine.crm.domain.enums;

/**
 * 可批量导入的业务模块（BP-06）。
 *
 * <p>20261102-chenweihua：全域有十几个列表页带「导入」按钮，
 * 但**它们不是同一件事** —— 客户导入的是「客户 + 联系人」，
 * 订单导入的是「订单 + 明细 + 金额校验」，字段形状完全不同。
 * 所以这里列的是**真的做了导入模板的模块**，其余模块点了导入会明确提示
 * 「该模块的批量导入尚未接入」，而不是拿一个假的空模板糊弄过去。
 *
 * <p>新增模块时要同时补：① 本枚举一项；② 一份 {@code CrmImportTemplate}
 * 实现；③ 前端向导的模板列。
 *
 * <p><b>枚举列的是「有导入按钮的域」，不是「已接入导入的域」</b> ——
 * 已接入与否由 {@code CrmImportTemplate} 的注册表决定。
 * 枚举里有但没有模板的域，点了导入会得到「「商机」的批量导入尚未接入」，
 * 而不是拿一个假的空模板糊弄过去；
 * 枚举里也必须有它，否则那句提示会露出 {@code opportunity} 这种英文标识，
 * 用户看不懂说的是哪个页面。
 */
public enum CrmImportModuleEnum {

    /** 客户（含联系人） */
    CUSTOMER("customer", "客户"),
    /** 联系人 */
    CONTACT("contact", "联系人"),
    /** 销售线索 */
    LEAD("lead", "线索"),
    /** 商机 */
    OPPORTUNITY("opportunity", "商机"),
    /** 订单 */
    ORDER("order", "订单"),
    /** 工单 */
    WORK_ORDER("work-order", "工单"),
    /** 回款单 */
    PAYMENT("payment", "回款单"),
    /** 退款单 */
    REFUND("refund", "退款单"),
    /** 回款计划 */
    PAYMENT_PLAN("payment-plan", "回款计划"),
    /** 发票 */
    INVOICE("invoice", "发票"),
    /** 费用单 */
    EXPENSE("expense", "费用单"),
    /** 报销单 */
    REIMBURSEMENT("reimbursement", "报销单"),
    /** 审批（办工申请） */
    APPROVAL("approval", "审批");

    private final String code;
    private final String label;

    CrmImportModuleEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是提示未接入） */
    public static CrmImportModuleEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (CrmImportModuleEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
