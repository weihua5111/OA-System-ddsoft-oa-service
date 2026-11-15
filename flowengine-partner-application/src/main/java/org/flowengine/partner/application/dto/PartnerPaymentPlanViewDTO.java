package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 付款计划视图（契约 02 卷 §2.4 / 附录 A.100.2 PaymentPlan，真源 demo/settlement.ts paymentPlanOf）。
 *
 * <p>发票侧视角的呈现状态（unpaid/approving/approved/paid/suspended/none），
 * 不等于付款申请状态；只有已挂账/已付款的发票才具备付款计划。id 一律字符串雪花。</p>
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
public class PartnerPaymentPlanViewDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String invoiceId;
    private String invoiceNo;
    private String partnerId;
    /** 账期天数 */
    private Integer termDays;
    private String dueDate;
    /** 含税应付（万元） */
    private BigDecimal grossAmount;
    /** 抵扣合计（万元） */
    private BigDecimal deductionTotal;
    /** 付款净额（万元） */
    private BigDecimal netAmount;
    /** 距离到期天数（负数=已逾期） */
    private Integer daysToDue;
    private Boolean overdue;
    /** unpaid/approving/approved/paid/suspended/none */
    private String status;
    /** 关联付款申请 id（无申请为空） */
    private String requestId;
}