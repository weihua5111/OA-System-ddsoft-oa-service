package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 报备归因调整入参（契约 04 卷 §4.5 POST /partner/offPortalDeal/{id}/attribution）。
 * 20261116-chenweihua：两字段均可选（缺省沿用现值）；比例 0–100，
 * 同机会归因合计（排除自身、排除已驳回）不得超过 100%。
 */
@Data
public class PartnerDealAttributionCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 归因类型：sourced/influenced（可选） */
    private String attributionType;

    /** 归因比例 0–100（可选） */
    private BigDecimal attributionPercent;
}