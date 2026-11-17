package org.flowengine.partner.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 新增承接方案入参（契约 05 卷 §5.8 POST /partner/exit/successor，真源 demo/exit.ts SuccessorInput）。
 * 20261116-chenweihua：exitId/successorId/category/share/note；缺省 status=proposed，partnerId 借父案件派生。
 * 承接方须 qualified 且≠退出方；share 0–1，同案件合计≤1。
 */
@Data
@Accessors(chain = true)
public class PartnerSuccessorCmd {

    /** 所属退出案件 id（必填） */
    private Long exitId;

    /** 承接方伙伴主档 id（必填，须 qualified 且≠退出方） */
    private Long successorId;

    /** 承接分类 successor_category：region/product/customer/service（必填） */
    private String category;

    /** 承接比例 0–1（必填，同案件合计≤1） */
    private BigDecimal share;

    /** 承接说明（必填） */
    private String note;
}