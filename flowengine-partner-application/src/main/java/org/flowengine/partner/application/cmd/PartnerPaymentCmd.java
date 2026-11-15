package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 付款申请入参（契约 02 卷 §2.4 POST /partner/settlement/payment）。
 *
 * <p>契约形状 {@code { invoiceId, amount, plan }}：amount 仅作展示参考，
 * 实际付款金额一律按发票净额（含税应付 − 抵扣合计）计算，防止客户端篡改；
 * plan 兼容两种语义——付款方式码（cash/note）或申请说明文本。
 * method 显式传入时优先；opinion 取 remark，其次 plan，最后系统兜底文案。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerPaymentCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 发票 id（必带） */
    private Long invoiceId;
    /** 申请金额（仅参考，实际按净额计算） */
    private BigDecimal amount;
    /** 付款方式码或申请说明（契约字段） */
    private String plan;
    /** 付款方式 cash/note（显式优先，缺省 cash） */
    private String method;
    /** 申请说明（优先作为审批轨迹意见） */
    private String remark;
}