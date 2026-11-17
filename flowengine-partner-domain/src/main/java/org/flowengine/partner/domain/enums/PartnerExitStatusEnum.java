package org.flowengine.partner.domain.enums;

import lombok.Getter;

/**
 * 退出案件状态（契约 05 卷 §5.8 专项族 exit，字典 exit_status）。
 * 20261116-chenweihua：真源 demo/exit.ts ExitStatus / exitStatusLabel / ACTIVE_EXIT_STATUSES。
 * draft 草稿 → checklist 清单核查 → approved 已批准·待执行 → executing 执行中 → completed 已完成；
 * draft/checklist/approved 可 cancelled 已取消（执行中不可取消）。
 */
@Getter
public enum PartnerExitStatusEnum {

    DRAFT("draft", "草稿"),
    CHECKLIST("checklist", "清单核查"),
    APPROVED("approved", "已批准·待执行"),
    EXECUTING("executing", "执行中"),
    COMPLETED("completed", "已完成"),
    CANCELLED("cancelled", "已取消");

    private final String code;
    private final String label;

    PartnerExitStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /** 按 code 取枚举，非法返回 null */
    public static PartnerExitStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (PartnerExitStatusEnum item : values()) {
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
        PartnerExitStatusEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 进行中状态（demo ACTIVE_EXIT_STATUSES）：同一伙伴存在其一即不可重复发起退出 */
    public boolean isActive() {
        return this == DRAFT || this == CHECKLIST || this == APPROVED || this == EXECUTING;
    }
}