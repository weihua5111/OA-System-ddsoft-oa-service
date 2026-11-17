package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 伙伴统计卡片（契约 01 卷 §1.2 GET /partner/info/stats，demo store.ts 口径逐字）。
 * 20261116-chenweihua：total=伙伴数；qualified=主档 qualified 数；
 * pending=准入申请 submitted 数（不是伙伴状态）；expiring=资质 expiring|expired 记录数；
 * amount=Σ 主档 annualAmount（万元）。默认 scope=mine 收敛。
 */
@Data
@Accessors(chain = true)
public class PartnerStatsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 伙伴总数（scope 内） */
    private long total;

    /** 合格伙伴数（主档 status='qualified'） */
    private long qualified;

    /** 待审核准入申请数（admission status='submitted'） */
    private long pending;

    /** 临期/过期资质记录数（qualification status ∈ {expiring, expired}） */
    private long expiring;

    /** 年度合作金额合计（万元） */
    private BigDecimal amount;
}