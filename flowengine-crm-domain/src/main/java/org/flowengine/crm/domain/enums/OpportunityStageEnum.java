package org.flowengine.crm.domain.enums;

/**
 * 商机销售阶段。
 *
 * <p>20261026-chenweihua：阶段是「谈单走到哪一步」，与「赢没赢」是两件事 ——
 * 阶段可以停在产品报价，输单也停在某个阶段上，所以两者分成两个枚举，不合并。
 *
 * <p>阶段取值与原型《CRM 中台-开发级功能清单》§6 的销售阶段一致：
 * 初步洽谈 → 深入沟通 → 产品报价 → 成交商机 / 流失商机。
 * 原型里「需求确认」「谈判中」是两个中间环节，合并后统一叫「深入沟通」——
 * 漏斗图上它们本来就是同一层，分成两段会让漏斗多出一级、转化率被摊薄。
 */
public enum OpportunityStageEnum {

    /** 初步洽谈 */
    INITIAL("initial", "初步洽谈"),
    /** 深入沟通 */
    COMMUNICATE("communicate", "深入沟通"),
    /** 产品报价 */
    QUOTE("quote", "产品报价"),
    /** 成交商机 */
    WON("won", "成交商机"),
    /** 流失商机 */
    LOST("lost", "流失商机");

    private final String code;
    private final String label;

    OpportunityStageEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是忽略） */
    public static OpportunityStageEnum ofCode(String code) {
        for (OpportunityStageEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
