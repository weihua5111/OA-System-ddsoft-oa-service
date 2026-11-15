package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 伙伴生命周期状态（契约 01 卷 §1.5 partner_status）。
 * 20261115-chenweihua：状态机 potential→registered→auditing→qualified→frozen→blacklisted→exited，
 * 流转只能经 POST /partner/info/status（必带原因、写 change_log）。
 * label 供状态机失败文案「不允许从「{当前}」流转到「{目标}」」使用。
 */
@Getter
public enum PartnerStatusEnum {

    POTENTIAL("potential", "潜在"),
    REGISTERED("registered", "已注册"),
    AUDITING("auditing", "审核中"),
    QUALIFIED("qualified", "合格"),
    FROZEN("frozen", "已冻结"),
    BLACKLISTED("blacklisted", "已黑名单"),
    EXITED("exited", "已退出");

    private final String code;
    private final String label;

    PartnerStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(String code) {
        return of(code) != null;
    }

    /** 中文显示名；非法 code 原样返回（文案里至少能看出传了什么） */
    public static String labelOf(String code) {
        PartnerStatusEnum item = of(code);
        return item == null ? code : item.label;
    }
}