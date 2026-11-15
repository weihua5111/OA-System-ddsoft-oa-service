package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 定标入参（契约 02 卷 §2.4，附录 A.100.1）。
 * 份额合计必须 = 1（±0.0001），每条 reason 必填；旧授标整体替换。
 */
@Data
public class PartnerRfqAwardCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 所属询价单 */
    private Long rfqId;
    /** 授标明细 */
    private List<Award> awards;

    /** 单条授标 */
    @Data
    public static class Award implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        /** 中标供应商 */
        private Long partnerId;
        /** 授标份额 0-1 */
        private BigDecimal share;
        /** 定标理由（必填） */
        private String reason;
    }
}