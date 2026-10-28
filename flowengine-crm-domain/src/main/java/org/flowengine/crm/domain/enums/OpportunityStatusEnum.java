package org.flowengine.crm.domain.enums;

/**
 * 商机状态。
 * 20261026-chenweihua：只认三态。多一态（如「暂停」）会让「赢单率」这类指标的分母说不清，
 * 而暂停的商机在原型里由阶段表达，不需要单独占一个状态。
 */
public enum OpportunityStatusEnum {

    /** 进行中 */
    OPEN("open", "进行中"),
    /** 赢单 */
    WON("won", "赢单"),
    /** 输单 */
    LOST("lost", "输单");

    private final String code;
    private final String label;

    OpportunityStatusEnum(String code, String label) {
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
    public static OpportunityStatusEnum ofCode(String code) {
        for (OpportunityStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
