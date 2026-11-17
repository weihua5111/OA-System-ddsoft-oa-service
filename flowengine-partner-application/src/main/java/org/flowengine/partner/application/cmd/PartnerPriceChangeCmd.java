package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 价格变更申请入参（契约 03 卷 §3.4 POST /partner/pricebook/change）。
 * 20261116-chenweihua：oldValue / oldPromoStart / oldPromoEnd 由服务端快照；
 * applicant / appliedAt / status 服务端维护。field 取值见 price_change_field 枚举。
 */
@Data
public class PartnerPriceChangeCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 价盘 id（必带） */
    private Long priceId;

    /** 变更字段：standardPrice / channelPrice / authPrice / promoPrice */
    private String field;

    /** 新价格（万元，必须大于 0） */
    private BigDecimal newValue;

    /** 变更原因（必填，审批依据） */
    private String reason;

    /** 促销起始日（promoPrice 变更必带），yyyy-MM-dd */
    private String promoStart;

    /** 促销结束日（promoPrice 变更必带），yyyy-MM-dd */
    private String promoEnd;
}
