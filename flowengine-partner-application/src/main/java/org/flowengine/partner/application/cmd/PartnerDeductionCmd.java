package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 抵扣项维护入参（契约 02 卷 §2.4 POST /partner/settlement/deduction，附录 A.100.2 Deduction）。
 *
 * <p>整组覆盖式更新：deductions 为全量抵扣项（传空数组即清空）。
 * 抵扣金额不能为负，合计不得超过含税应付；已付款发票不能修改。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerDeductionCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 发票 id（必带） */
    private Long invoiceId;
    /** 全量抵扣项 */
    private List<Deduction> deductions;

    /** 抵扣项 */
    @Data
    public static class Deduction implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        /** rebate/warranty/tax */
        private String type;
        /** 抵扣金额（万元） */
        private BigDecimal amount;
        private String note;
    }
}