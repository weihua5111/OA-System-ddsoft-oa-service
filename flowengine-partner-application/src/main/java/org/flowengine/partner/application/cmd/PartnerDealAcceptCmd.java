package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 报备受理/驳回入参（契约 04 卷 §4.5 POST /partner/offPortalDeal/accept）。
 * 20261116-chenweihua：受理时校验机会归因合计 ≤100% 与同客户保护期唯一性。
 */
@Data
public class PartnerDealAcceptCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 报备 id（必填） */
    private Long id;

    /** true 受理 / false 驳回（必填） */
    private Boolean accepted;
}