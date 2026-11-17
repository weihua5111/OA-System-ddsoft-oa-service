package org.flowengine.partner.application.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Map;

/**
 * 伙伴激励总成本出参（契约 04 卷 §4.2 GET /partner/incentive/cost：{ total, byType }）。
 * 20261116-chenweihua：total = Σ 计提额 + Σ 价格保护差价（approved/settled），scale4；
 * byType 五键 rebate/mdf/spif/ship_debit/price_protection 恒在（缺省 0）。
 * 计提按政策类型归集；政策缺失/已软删的计提跳过 byType 但仍计 total（demo 同源）。
 */
@Data
public class PartnerIncentiveCostVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 总成本（万元，scale4） */
    private BigDecimal total;

    /** 按激励类型拆分（五键恒在） */
    private Map<String, BigDecimal> byType;
}