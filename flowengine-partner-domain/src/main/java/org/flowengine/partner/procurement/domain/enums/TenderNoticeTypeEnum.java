package org.flowengine.partner.procurement.domain.enums;

import lombok.Getter;

/**
 * 公告类型（契约 06 卷 §6.2，字典 tender_notice_type）。
 * 20261117-chenweihua：真源 demo/procurement.ts noticeTypeLabel（11 类，含比价/出售/询比价信息型）。
 */
@Getter
public enum TenderNoticeTypeEnum {

    TENDER("tender", "招标公告"),
    PREQUALIFICATION("prequalification", "资格预审公告"),
    CHANGE("change", "变更公告"),
    CLARIFICATION("clarification", "澄清公告"),
    CANDIDATE("candidate", "中标候选人公示"),
    RESULT("result", "中标结果公告"),
    DISCARD("discard", "废标公告"),
    COMPARISON("comparison", "比价公告"),
    SALE("sale", "竞价出售公告"),
    INQUIRY("inquiry", "询比价公告"),
    SALE_RESULT("sale_result", "出售中标公告");

    private final String code;
    private final String label;

    TenderNoticeTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TenderNoticeTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (TenderNoticeTypeEnum item : values()) {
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
        TenderNoticeTypeEnum item = of(code);
        return item == null ? code : item.label;
    }

    /** 是否结果类公告（candidate/result/sale_result，对外结果接口口径） */
    public static boolean isResult(String code) {
        return CANDIDATE.code.equals(code) || RESULT.code.equals(code) || SALE_RESULT.code.equals(code);
    }
}