package org.flowengine.crm.domain.imports;

/**
 * 导入提示的严重级别（BP-06）。
 *
 * <p>20261102-chenweihua：**不是所有「异常提示」都意味着这行导不进去**。
 * 原型《批量导入》的异常提示区里有两类内容：
 * <ul>
 *   <li>「【客户名称】字段不能为空」「【手机号】字段格式不正确」——
 *       这行**真的有问题**，导进去就是脏数据，必须跳过；</li>
 *   <li>「已存在名称为【xxx】的客户，如果继续导入将会更新这条客户的数据」——
 *       这行**没问题**，只是提醒你它会覆盖谁，照样要导。</li>
 * </ul>
 *
 * <p>两种混在一起记成同一种「错误」，结果就是：明明能导的行被跳过了，
 * 用户看着「异常条数 3」却不知道为什么这三行没进去。
 */
public enum CrmImportSeverityEnum {

    /** 致命：该行不会入库 */
    ERROR("error", "错误"),
    /** 提醒：该行仍会入库（如同名会被更新） */
    WARNING("warning", "提示");

    private final String code;
    private final String label;

    CrmImportSeverityEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，未知 code 返回 null */
    public static CrmImportSeverityEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (CrmImportSeverityEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
