package org.flowengine.crm.domain.imports;

/**
 * 一行的校验提示（BP-06）。
 *
 * <p>20261102-chenweihua：错误要带**行号**，因为用户手上是一份 Excel，
 * 他唯一能定位问题的办法就是「第几行、哪一列、为什么」——
 * 只说「手机号格式不正确」，用户得自己一行行找。
 *
 * <p><b>严重级别分两级</b>（见 {@link CrmImportSeverityEnum}）：
 * ERROR 的行不入库；WARNING 的行照常入库（如同名会被更新）。
 *
 * @param row      行号（从 1 开始，与 Excel 里看到的行号一致）
 * @param field    出错的业务字段名（模板里定义的 field，不是表头）
 * @param message  人话提示（前端直接显示，不做二次拼装）
 * @param severity 严重级别
 */
public record CrmImportError(int row, String field, String message, CrmImportSeverityEnum severity) {

    /** 必填缺值（致命） */
    public static CrmImportError missing(int row, String field, String message) {
        return new CrmImportError(row, field, message, CrmImportSeverityEnum.ERROR);
    }

    /** 格式不对（致命） */
    public static CrmImportError invalid(int row, String field, String message) {
        return new CrmImportError(row, field, message, CrmImportSeverityEnum.ERROR);
    }

    /**
     * 与已有数据冲突（提醒）。
     *
     * <p>20261102-chenweihua：唯一性冲突**不阻止入库** ——
     * 原型说的是「如果继续导入将会更新这条客户的数据」，
     * 所以这行照导，只是要告诉用户它会覆盖谁。
     */
    public static CrmImportError conflict(int row, String field, String message) {
        return new CrmImportError(row, field, message, CrmImportSeverityEnum.WARNING);
    }

    /**
     * 与已有数据冲突，且**不能自动合并**（致命）。
     *
     * <p>20261102-chenweihua：与 {@link #conflict(int, String, String)} 的区别是
     * 「这一行到底能不能导进去」——
     * 同名客户可以自动合并（更新那一条），但手机号已被**别人**占用时，
     * 无论新建还是更新都会撞唯一约束 ⇒ 这一行导不进去。
     *
     * <p>所以它必须是 ERROR：标成 warning 的话，预览说「只是提醒」，
     * 用户点入库那一行才失败 —— 预览与入库口径不一致，
     * 正是导入流程最不能出现的那种事。
     */
    public static CrmImportError blocked(int row, String field, String message) {
        return new CrmImportError(row, field, message, CrmImportSeverityEnum.ERROR);
    }
}
