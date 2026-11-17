package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 库存快照新增/修改入参（契约 04 卷通用资源 stockSnapshot / 附录 A.53，owner 档）。
 * 20261116-chenweihua：value 为库存价值（万元，DDL 列 stock_value）；
 * agedDays 库龄天数缺省 0；channelLevel 渠道层级缺省空串。
 */
@Data
public class PartnerStockSnapshotCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 伙伴 id（必填） */
    private Long partnerId;

    /** 期间 yyyy-MM（必填） */
    private String period;

    /** SKU（必填） */
    private String sku;

    /** 产品名称（必填） */
    private String product;

    /** 库存数量（件，缺省 0） */
    private Integer qty;

    /** 库存价值（万元，缺省 0） */
    private BigDecimal value;

    /** 库龄天数（缺省 0） */
    private Integer agedDays;

    /** 渠道层级（缺省空串） */
    private String channelLevel;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}