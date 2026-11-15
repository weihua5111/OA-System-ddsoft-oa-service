package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 采购订单状态（契约 02 卷 §2.3，真源 demo/fulfillment.ts OrderStatus）。
 *
 * <p>草稿 → 已确认 → 生产中 → 已发运 → 部分收货 → 已收货 → 已关闭（可取消）。
 * 取值以前端 demo 真源为准（附录由 demo 生成）。
 */
@Getter
public enum PartnerOrderStatusEnum {

    DRAFT("draft", "草稿"),
    CONFIRMED("confirmed", "已确认"),
    PRODUCING("producing", "生产中"),
    SHIPPED("shipped", "已发运"),
    PARTIAL_RECEIVED("partial_received", "部分收货"),
    RECEIVED("received", "已收货"),
    CLOSED("closed", "已关闭"),
    CANCELLED("cancelled", "已取消");

    private final String code;
    private final String label;

    PartnerOrderStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerOrderStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerOrderStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 状态中文标签（变更/确认等文案用），未知 code 原样返回 */
    public static String labelOf(String code) {
        PartnerOrderStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}
