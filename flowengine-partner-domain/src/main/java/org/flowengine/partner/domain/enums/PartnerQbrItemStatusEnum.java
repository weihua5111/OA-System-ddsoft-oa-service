package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * QBR 改进项状态（契约 01 卷 §1.3 qbrReview/item，demo QbrItem.status 逐字）。
 * 20261116-chenweihua：<b>未闭环口径 = open|doing</b>（清单/页面/侧边栏徽标共用，{@link #isUnclosed(String)}）。
 * label 逐字取 PvQbrItems.vue statusLabel。
 */
@Getter
public enum PartnerQbrItemStatusEnum {

    OPEN("open", "待启动"),
    DOING("doing", "进行中"),
    DONE("done", "已完成"),
    CLOSED("closed", "已闭环");

    private final String code;
    private final String label;

    PartnerQbrItemStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PartnerQbrItemStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerQbrItemStatusEnum item : values()) {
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
        PartnerQbrItemStatusEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 未闭环 = open|doing（demo unclosedQbrItems 口径） */
    public static boolean isUnclosed(String code) {
        return OPEN.code.equals(code) || DOING.code.equals(code);
    }
}
