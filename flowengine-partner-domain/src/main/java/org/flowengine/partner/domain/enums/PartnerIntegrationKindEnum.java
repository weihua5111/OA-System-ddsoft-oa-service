package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 集成系统类型（契约 05 卷 §5.9 专项族 integration，字典 integration_kind）。
 * 20261116-chenweihua：真源 demo/integration.ts IntegrationKind / integrationKindLabel。
 */
@Getter
public enum PartnerIntegrationKindEnum {

    ERP("erp", "ERP 财务核算"),
    SRM("srm", "SRM 供应商平台"),
    TAX("tax", "税务发票"),
    BANK("bank", "银行支付"),
    CRM("crm", "CRM 客户"),
    WMS("wms", "WMS 仓储");

    private final String code;
    private final String label;

    PartnerIntegrationKindEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerIntegrationKindEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerIntegrationKindEnum item : values()) {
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
        PartnerIntegrationKindEnum item = of(code);
        return item == null ? code : item.label;
    }
}