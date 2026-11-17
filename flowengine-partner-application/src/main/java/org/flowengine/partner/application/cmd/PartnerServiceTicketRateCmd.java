package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 回访评价服务工单入参（契约 05 卷 §5.4 POST /partner/service/ticket/{id}/rate）。
 *
 * <p>20261116-chenweihua：守卫序 状态=resolved/closed → 未评价 → 评分 1–5 整数 →
 * 低分（≤3）原因必填。score 用 BigDecimal 承接以严格校验整数性
 * （Integer 会把 3.5 静默截断成 3，违背 demo Number.isInteger 口径）；路径 id 由 Controller 回填。</p>
 */
@Data
public class PartnerServiceTicketRateCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 工单 id（路径回填） */
    private Long id;
    /** 满意度评分（必填，1–5 整数） */
    private BigDecimal score;
    /** 回访意见（低分必填原因，便于改进） */
    private String comment;
}