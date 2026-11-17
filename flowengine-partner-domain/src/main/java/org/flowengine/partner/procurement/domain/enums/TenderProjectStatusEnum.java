package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 项目/标段状态（契约 06 卷 §6.2/§6.4，字典 tender_project_status）。
 * 20261117-chenweihua：真源 demo/procurement.ts projectStatusLabel / stageIndex。
 * 主流程 draft→planning→published→registering→bidding→opening→evaluating→awarding→publicity→awarded→closed；
 * 旁路 cancelled/failed（stageIndex = -1）。
 */
@Getter
public enum TenderProjectStatusEnum {

    DRAFT("draft", "草稿", 0),
    PLANNING("planning", "立项待审", 1),
    PUBLISHED("published", "已公告", 2),
    REGISTERING("registering", "报名中", 3),
    BIDDING("bidding", "投标中", 4),
    OPENING("opening", "开标中", 5),
    EVALUATING("evaluating", "评标中", 6),
    AWARDING("awarding", "待定标", 7),
    PUBLICITY("publicity", "公示中", 8),
    AWARDED("awarded", "已定标", 9),
    CLOSED("closed", "已归档", 10),
    CANCELLED("cancelled", "已取消", -1),
    FAILED("failed", "已流标", -1);

    private final String code;
    private final String label;
    private final int stageIndex;

    TenderProjectStatusEnum(String code, String label, int stageIndex) {
        this.code = code;
        this.label = label;
        this.stageIndex = stageIndex;
    }

    public static TenderProjectStatusEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderProjectStatusEnum item : values()) {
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
        TenderProjectStatusEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 阶段序号（旁路 cancelled/failed 为 -1）；非法 code 返回 -1 */
    public static int stageIndexOf(String code) {
        TenderProjectStatusEnum item = of(code);
        return item == null ? -1 : item.stageIndex;
    }

    /** 上线状态集 published/registering/bidding（上线项目数/金额口径） */
    public static boolean isOnline(String code) {
        return PUBLISHED.code.equals(code) || REGISTERING.code.equals(code) || BIDDING.code.equals(code);
    }

    /** 成交状态集 publicity/awarded/closed（成交项目数/金额口径） */
    public static boolean isDeal(String code) {
        return PUBLICITY.code.equals(code) || AWARDED.code.equals(code) || CLOSED.code.equals(code);
    }

    /** 报备状态集 draft/planning（立项报备数/金额口径） */
    public static boolean isReport(String code) {
        return DRAFT.code.equals(code) || PLANNING.code.equals(code);
    }
}