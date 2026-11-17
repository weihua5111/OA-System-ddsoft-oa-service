package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 同类伙伴对标（契约 05 卷 §5.10 GET /partner/analytics/peer/{partnerId}，附录 PeerBenchmark 逐字）。
 * 20261116-chenweihua：同角色内取贡献额/强度/风险中位数做对比（demo peerBenchmarkOf 逐字）。
 * 无角色或同类伙伴&lt;2 → 服务返回 null（R.ok(null)）。contributionRatio=本伙伴贡献/中位数（保留 2 位小数），
 * verdict 阈值 ≥1.3 显著优于 / ≥1.1 略优于 / ≤0.7 明显低于 / ≤0.9 略低于 / else 与同类持平。
 */
@Data
@Accessors(chain = true)
public class PartnerPeerBenchmarkDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 同类伙伴数（含自身） */
    private Integer peerCount;

    /** 同类伙伴贡献额中位数（万元） */
    private BigDecimal medianContribution;

    /** 同类伙伴关系强度中位数 0–100 */
    private Integer medianStrength;

    /** 同类伙伴风险分中位数 0–100 */
    private Integer medianRisk;

    /** 本伙伴贡献额相对中位数的倍数（1 表示持平，保留 2 位小数） */
    private BigDecimal contributionRatio;

    /** 相对中位数的评价 */
    private String verdict;
}