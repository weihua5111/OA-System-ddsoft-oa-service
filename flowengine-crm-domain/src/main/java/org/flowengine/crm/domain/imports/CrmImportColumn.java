package org.flowengine.crm.domain.imports;

/**
 * 导入模板的一列（BP-06）。
 *
 * <p>20261102-chenweihua：一列要同时说清三件事 ——
 * 表头叫什么（用户看到的）、落到哪个业务字段（代码认的）、能不能空（校验用的）。
 *
 * <p><b>「必填」不是一个简单的布尔</b>：客户的「客户名称」必填，
 * 而「客户归属」不填就由服务端按当前登录人补 —— 这两件事对用户的提示不一样，
 * 前者要报错，后者要接受。所以必填列的 {@link #requiredMessage()} 直接给
 * 「异常提示」里那句话，而不是让上层拼。
 *
 * @param header  表头名（用户在 Excel 里看到的，必须与原型一致）
 * @param field   业务字段名（落库时用的键）
 * @param required 是否必填
 * @param requiredMessage 必填时的错误文案（给用户看的中文）
 */
public record CrmImportColumn(String header, String field, boolean required, String requiredMessage) {

    /** 必填列的默认文案 */
    public static CrmImportColumn required(String header, String field) {
        return new CrmImportColumn(header, field, true, "【" + header + "】字段不能为空");
    }

    /** 选填列 */
    public static CrmImportColumn optional(String header, String field) {
        return new CrmImportColumn(header, field, false, null);
    }
}
