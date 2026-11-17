package org.flowengine.partner.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 记分卡流转留痕（契约 05 卷附录 A.100.10 ScorecardLog，performance.ts ScorecardLog）。
 * 20261116-chenweihua：落 fe_partner_scorecard.logs text JSON 数组的元素形状；
 * stage 取 scoring / review / publish，at 为 yyyy-MM-dd。
 */
@Data
@Accessors(chain = true)
public class PartnerScorecardLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 留痕日期 yyyy-MM-dd */
    private String at;

    /** 操作人 */
    private String actor;

    /** 动作（提交评分 / 复核通过 / 复核打回 / 发布记分卡） */
    private String action;

    /** 意见 */
    private String opinion;

    /** 阶段：scoring / review / publish */
    private String stage;
}
