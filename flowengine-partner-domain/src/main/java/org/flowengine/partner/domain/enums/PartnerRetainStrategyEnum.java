package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 退出后关系保留策略（契约 05 卷 §5.8 专项族 exit，字典 retain_strategy）。
 * 20261116-chenweihua：真源 demo/exit.ts RetainStrategy / retainStrategyLabel / retainStatusMap。
 * archive 归档退出 → exited；blacklist 列入黑名单 → blacklisted；reactivate 保留可再激活 → frozen。
 */
@Getter
public enum PartnerRetainStrategyEnum {

    ARCHIVE("archive", "归档退出"),
    BLACKLIST("blacklist", "列入黑名单"),
    REACTIVATE("reactivate", "保留可再激活");

    private final String code;
    private final String label;

    PartnerRetainStrategyEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerRetainStrategyEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerRetainStrategyEnum item : values()) {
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
        PartnerRetainStrategyEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 完成退出落地的伙伴目标状态 code（demo retainStatusMap）：archive→exited / blacklist→blacklisted / reactivate→frozen */
    public String targetStatusCode() {
        switch (this) {
            case ARCHIVE:
                return PartnerStatusEnum.EXITED.getCode();
            case BLACKLIST:
                return PartnerStatusEnum.BLACKLISTED.getCode();
            case REACTIVATE:
                return PartnerStatusEnum.FROZEN.getCode();
            default:
                return null;
        }
    }
}