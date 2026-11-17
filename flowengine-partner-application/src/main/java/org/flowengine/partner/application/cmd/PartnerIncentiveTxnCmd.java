package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 激励交易流水新增/修改入参（契约 04 卷专项族 incentive / 附录 A.50，owner 档）。
 * 20261116-chenweihua：txnType 收 sell_in/sell_out/invoice 三值（invoice 不参与计提引擎取数）；
 * txnDate 为 yyyy-MM-dd 字符串（PO 层 date 列，Converter 校验格式）。
 */
@Data
public class PartnerIncentiveTxnCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 伙伴 id（必填） */
    private Long partnerId;

    /** 交易类型：sell_in/sell_out/invoice（必填） */
    private String txnType;

    /** 期间 yyyy-MM（必填） */
    private String period;

    /** 产品（必填） */
    private String product;

    /** 数量（件，缺省 0） */
    private Integer qty;

    /** 金额（万元，缺省 0） */
    private BigDecimal amount;

    /** 交易日期 yyyy-MM-dd（必填） */
    private String txnDate;

    /** 来源单据号（必填） */
    private String sourceDoc;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}