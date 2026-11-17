package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 敏感字段类型（契约 01 卷 §1.3 sensitiveChange，demo SensitiveFieldType 逐字）。
 * 20261116-chenweihua：create 白名单校验「不支持变更该字段」。
 * 主档落点映射（期满生效时）：tax_no→credit_code（带唯一性查重）、payee_name→name、
 * bank_account→bank_account（迁移 26 新增列）。label 逐字取 demo sensitiveFieldLabel。
 */
@Getter
public enum PartnerSensitiveFieldTypeEnum {

    BANK_ACCOUNT("bank_account", "银行账号"),
    TAX_NO("tax_no", "纳税人识别号"),
    PAYEE_NAME("payee_name", "收款主体名称");

    private final String code;
    private final String label;

    PartnerSensitiveFieldTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerSensitiveFieldTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerSensitiveFieldTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 中文显示名；非法 code 原样返回 */
    public static String labelOf(String code) {
        PartnerSensitiveFieldTypeEnum item = of(code);
        return item == null ? code : item.label;
    }
}
