package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 计提试算入参（契约 04 卷 §4.2 POST /partner/incentive/simulate，绝不落库）。
 * 20261116-chenweihua：partnerIds 可选，限定试算范围（计算后后置过滤）。
 */
@Data
public class PartnerAccrualSimulateCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 政策 id（必填） */
    private Long policyId;

    /** 限定伙伴范围（可选） */
    private List<Long> partnerIds;
}