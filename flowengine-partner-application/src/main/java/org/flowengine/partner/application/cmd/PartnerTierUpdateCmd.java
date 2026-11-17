package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * Kraljic 分层调整动作入参（契约 01 卷 §1.3 POST /partner/partnerTier/update）。
 * 20261116-chenweihua：{ id, patch, reason } —— reason 必填落 remark 留痕；
 * patch 为 Partial&lt;PartnerTier&gt;（非 null 字段才应用），quadrant 非空触发政策字段重算。
 * 与通用 PUT 共用 applyTierPatch，但 PUT 不要求 reason。
 */
@Data
public class PartnerTierUpdateCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 部分更新字段（非 null 才应用；id/partnerId/version 被忽略） */
    private PartnerTierCmd patch;

    /** 分层调整原因（必填，落 fe_partner_tier.remark） */
    private String reason;
}