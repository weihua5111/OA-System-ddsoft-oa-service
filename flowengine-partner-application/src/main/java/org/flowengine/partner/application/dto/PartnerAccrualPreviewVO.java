package org.flowengine.partner.application.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 计提试算出参（契约 04 卷 §4.2 AccrualPreviewVO：{ lines, total }，绝不落库）。
 * 20261116-chenweihua：lines 每行 { partnerId, amount=计提额, basis=基数, detail=命中说明 }；
 * total = Σ amount（scale4）。
 */
@Data
public class PartnerAccrualPreviewVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 试算明细行 */
    private List<Line> lines;

    /** 合计计提额（万元，scale4） */
    private BigDecimal total;

    /** 试算明细行 */
    @Data
    public static class Line implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 伙伴 id */
        private Long partnerId;

        /** 计提金额（万元） */
        private BigDecimal amount;

        /** 计提基数（万元；qty 口径为件数） */
        private BigDecimal basis;

        /** 命中说明 */
        private String detail;
    }
}