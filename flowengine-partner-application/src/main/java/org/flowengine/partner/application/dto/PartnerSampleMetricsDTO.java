package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 样品验证域指标卡（契约 02 卷 §2.5 派生端点 GET /partner/sample/metrics，
 * 真源 demo/sample.ts sampleMetrics）。
 *
 * <p>合格率=合格/(合格+不合格)，0–1 保留 4 位，无已出结论记录为 null；
 * pendingOverdue=待验收且送检至今超过 SAMPLE_PENDING_DAYS（5 天）的记录数。</p>
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
public class PartnerSampleMetricsDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Integer total;
    /** 待验收数 */
    private Integer pending;
    /** 验证中数 */
    private Integer testing;
    private Integer passed;
    private Integer failed;
    private Integer cancelled;
    /** 合格率（0–1），无已出结论记录为 null */
    private BigDecimal passRate;
    /** 待验收超期数（送检后超过 5 天仍未启动验收） */
    private Integer pendingOverdue;
}