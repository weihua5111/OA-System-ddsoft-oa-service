package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 培训域指标卡（契约 05 卷 §5.5 派生端点 GET /partner/training/metrics，training.ts trainingMetrics 逐字）。
 * 20261116-chenweihua：比率 0–1 保留 4 位，无样本为 null；
 * planCompletionRate=completed/非cancelled；examPassRate=通过/全部；firstAttemptPassRate=首考通过/首考；
 * goldEligible=持认证伙伴中金牌门禁通过数；complianceRisk=合规风险伙伴数；expiringCerts=临期证书数。
 */
@Data
@Accessors(chain = true)
public class PartnerTrainingMetricsDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Integer totalPlans;
    /** 逾期计划数（未完成未取消且目标日期已过） */
    private Integer overduePlans;
    /** 活跃计划数（planned + in_progress） */
    private Integer activePlans;
    private Integer completedPlans;
    /** 计划完成率（completed/非cancelled），无有效计划为 null */
    private BigDecimal planCompletionRate;

    private Integer examCount;
    /** 考试通过率（≥80 分/全部），无考试为 null */
    private BigDecimal examPassRate;
    /** 首考通过率（首考≥80/首考），无首考为 null */
    private BigDecimal firstAttemptPassRate;

    /** 金牌门禁通过的持认证伙伴数 */
    private Integer goldEligible;
    /** 合规风险伙伴数（持有效 certified+ 但合规门禁未过） */
    private Integer complianceRisk;
    /** 临期证书数（剩余 ≤60 天） */
    private Integer expiringCerts;
}