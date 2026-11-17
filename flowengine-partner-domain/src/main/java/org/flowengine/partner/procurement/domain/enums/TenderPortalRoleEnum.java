package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 门户角色（契约 06 卷 §6.6 / 05 卷 identity，字典 tender_portal_role）。
 * 20261117-chenweihua：真源 demo/identity.ts PortalRole / ROLE_LABEL。
 * 对外工作台 supplier/dealer/partner/expert/judge；内部待办 buyer/agent/supervisor/expert/judge；guest 访客（仅公开端点）。
 * 生产态角色从验签 token 派生（00 卷 §8.1），不接收客户端自报。
 */
@Getter
public enum TenderPortalRoleEnum {

    GUEST("guest", "访客"),
    SUPPLIER("supplier", "供应商"),
    DEALER("dealer", "渠道商"),
    PARTNER("partner", "生态伙伴"),
    EXPERT("expert", "评标专家"),
    JUDGE("judge", "评委"),
    AGENT("agent", "招标代理"),
    BUYER("buyer", "采购方"),
    SUPERVISOR("supervisor", "监督");

    private final String code;
    private final String label;

    TenderPortalRoleEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderPortalRoleEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderPortalRoleEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    public static String labelOf(String code) {
        TenderPortalRoleEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 是否专家/评委（评标工作台口径） */
    public static boolean isExpert(String code) {
        return EXPERT.code.equals(code) || JUDGE.code.equals(code);
    }

    /** 是否采购内部作业角色（buyer/agent，内部待办同口径） */
    public static boolean isBuyerSide(String code) {
        return BUYER.code.equals(code) || AGENT.code.equals(code);
    }
}