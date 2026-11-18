package org.flowengine.partner.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 记分卡环比（契约 05 卷 §5.3 派生口径，performance.ts trendOf）。
 * 20261116-chenweihua：delta 保留 1 位小数；|delta| ≤ 1 视为持平（TREND_FLAT_DELTA），
 * 避免 0.1 分抖动被读成趋势。direction 取 up / flat / down。
 */
@Data
@Accessors(chain = true)
public class PartnerScorecardTrend implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 分差（本期 - 上期，保留 1 位小数） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal delta;

    /** 方向：up / flat / down */
    private String direction;
}
