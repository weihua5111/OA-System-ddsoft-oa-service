package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 付款通用桥接投影（契约附录 A.26，/partner/payment 简化形）。
 *
 * <p>由付款计划视图投影（已挂账/已付款发票）：有付款申请取申请（applied/approved/paid），
 * 无申请为 planned（id 取发票 id）。payNo="PAY"+id、supplier=伙伴简称、amount=申请金额或净额（万元）、
 * dueDate=发票账期到期日、terms="月结"+账期天数。</p>
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
public class PartnerPaymentBriefDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String payNo;
    private String supplier;
    /** 金额（万元） */
    private BigDecimal amount;
    private String dueDate;
    /** planned/applied/approved/paid */
    private String status;
    private String terms;
}