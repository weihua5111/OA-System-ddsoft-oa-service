package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 到货通知单 ASN 建单入参（契约 02 卷 §2.3 POST /partner/fulfillment/asn）。
 *
 * <p>demo 无 ASN 创建动作，契约未列特殊规则 ⇒ 按常规建单：poId/partnerId/items/shipDate/eta，
 * status 默认 in_transit，asnNo 系统生成。partnerId 缺省随订单。
 */
@Data
public class PartnerAsnCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;
    /** 乐观锁版本号（修改必带） */
    private Integer version;

    private Long poId;
    private Long partnerId;
    /** 发运日期 yyyy-MM-dd */
    private String shipDate;
    /** 预计到货日期 yyyy-MM-dd */
    private String eta;
    private String remark;
    /** 发运明细 [{sku,qty,batch}] */
    private List<Item> items;

    /** 发运明细行 */
    @Data
    public static class Item implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String sku;
        private BigDecimal qty;
        private String batch;
    }
}
