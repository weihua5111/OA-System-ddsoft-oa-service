package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 发票通用桥接投影（契约附录 A.25，/partner/invoice 简化形）。
 *
 * <p>由 fe_partner_invoice 投影（与专项 /partner/settlement/invoice 共用同一张表）。
 * invNo=发票号、recNo=收货单号、supplier=伙伴简称、amount=含税金额（万元）、taxRate 0–1；
 * status 映射 registered/matched/mismatched；poOk=单价与税率均无差异、receiptOk=数量无差异、
 * invoiceOk=三单整体无差异。</p>
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
public class PartnerInvoiceBriefDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String invNo;
    private String recNo;
    private String supplier;
    /** 含税金额（万元） */
    private BigDecimal amount;
    /** 税率（0–1） */
    private BigDecimal taxRate;
    /** registered/matched/mismatched */
    private String status;
    private Boolean poOk;
    private Boolean receiptOk;
    private Boolean invoiceOk;
}