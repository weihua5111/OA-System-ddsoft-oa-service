package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 提交报价入参（契约 02 卷 §2.3，附录 A.100.1）。
 *
 * <p>20261115-chenweihua：兼容契约 {@code lines:[{sku,price,lead}]} 与 demo 单条 {@code price}
 * （未传 lines 时把单价铺到该 RFQ 的全部明细行）。同 RFQ 同伙伴非 rejected 报价去重覆盖。
 * quotedAt/validUntil/status/score 为系统维护字段。
 */
@Data
public class PartnerRfqQuoteCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    /** 所属询价单 */
    private Long rfqId;
    /** 报价供应商 */
    private Long partnerId;

    /** 单条报价单价 元/件（demo 形状，lines 为空时铺到全部明细） */
    private BigDecimal price;
    /** 报价行（契约形状，优先） */
    private List<Line> lines;

    /** 税率 0-1 */
    private BigDecimal taxRate;
    /** 交期（天） */
    private Integer leadDays;
    /** 付款条件 */
    private String paymentTerm;
    private String note;

    /** 乐观锁版本号：通用修改必带 */
    private Integer version;

    /** 报价行 */
    @Data
    public static class Line implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String itemId;
        private String sku;
        /** 报价单价 元/件 */
        private BigDecimal price;
        private Integer lead;
    }
}