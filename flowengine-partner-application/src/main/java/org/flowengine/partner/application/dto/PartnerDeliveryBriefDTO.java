package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 到货单通用桥接投影（契约附录 A.22，/partner/delivery 简化形）。
 *
 * <p>20261115-chenweihua：由 fe_partner_asn 投影（无需独立 fe_partner_delivery 表）。
 * poNo/supplier 关联解析，status 映射到桥接枚举（shipped/received/inspecting/accepted/rejected），
 * qty=发运数量合计，batch=首行批次。
 */
@Data
@Accessors(chain = true)
public class PartnerDeliveryBriefDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String asnNo;
    private String poNo;
    private String supplier;
    private String shipDate;
    private String eta;
    /** shipped/received/inspecting/accepted/rejected */
    private String status;
    private BigDecimal qty;
    private String batch;
}
