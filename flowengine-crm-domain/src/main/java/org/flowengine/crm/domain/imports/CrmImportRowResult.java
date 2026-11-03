package org.flowengine.crm.domain.imports;

/**
 * 一行的入库结果（BP-06）。
 *
 * <p>20261102-chenweihua：入库失败与校验失败是**两件事** ——
 * 校验失败是「这行数据不对」，入库失败是「数据没问题但写不进去」
 * （唯一键冲突、数据库约束、外键不存在）。
 * 两者的提示口径不同，所以分开。
 *
 * @param success 是否成功
 * @param message 失败原因（成功时为 null）
 */
public record CrmImportRowResult(boolean success, String message) {

    /** 成功 */
    public static CrmImportRowResult ok() {
        return new CrmImportRowResult(true, null);
    }

    /** 失败 */
    public static CrmImportRowResult fail(String message) {
        return new CrmImportRowResult(false, message);
    }
}
