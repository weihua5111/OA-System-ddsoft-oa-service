package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 复审完成动作入参（契约 01 卷 §1.3 POST /partner/reviewPlan/complete）。
 * 20261116-chenweihua：仅 in_progress 可完成、notes 必填、score 0~100；
 * 副作用 done + lastReviewDate=当日 + nextReviewDate=当日+30。
 *
 * <p>expiredQualificationIds / revokedQualificationIds 为契约先行补充的可选入参
 * （demo completeReview 的 outcome 不含资质信息，契约要求联动但未定义入参机制，故在此收敛）：
 * 校验归属同一伙伴 + scope 后置 expired/revoked 并各写一条资质流水；缺省不联动。
 */
@Data
public class PartnerReviewCompleteCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 复审结论：pass / conditional / fail */
    private String result;

    /** 复审得分 0~100（必填） */
    private BigDecimal score;

    /** 复审结论说明（必填） */
    private String notes;

    /** 联动置为已过期（expired）的资质 id 列表（可选） */
    private List<Long> expiredQualificationIds;

    /** 联动置为已吊销（revoked）的资质 id 列表（可选） */
    private List<Long> revokedQualificationIds;
}