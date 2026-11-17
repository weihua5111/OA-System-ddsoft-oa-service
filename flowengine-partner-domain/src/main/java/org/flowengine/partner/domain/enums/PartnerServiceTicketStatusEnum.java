package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 服务工单状态（契约 05 卷 §5.4 / 附录 A.100.11，service.ts TicketStatus）。
 * 20261116-chenweihua：五状态 SLA 流转（与桥接工单 open/assigned/resolved 是两套形状）：
 * open → processing ⇄ pending → resolved → closed，closed 可 reopen 回 processing。
 */
@Getter
public enum PartnerServiceTicketStatusEnum {

    OPEN("open", "待受理"),
    PROCESSING("processing", "处理中"),
    PENDING("pending", "待伙伴反馈"),
    RESOLVED("resolved", "已解决"),
    CLOSED("closed", "已关闭");

    private final String code;
    private final String label;

    PartnerServiceTicketStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerServiceTicketStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerServiceTicketStatusEnum item : values()) {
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
        PartnerServiceTicketStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}