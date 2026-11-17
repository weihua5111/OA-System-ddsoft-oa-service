package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 销售订单新增/修改入参（契约 03 卷通用资源 sellOrder / 附录 A.39）。
 * 20261116-chenweihua：桥接简化形状，与专项渠道订单（authorization/order）是两个资源；
 * date 对应表列 order_date；status 缺省 pending；归属缺省取当前登录人。
 */
@Data
public class PartnerSellOrderCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 订单号（必填） */
    private String orderNo;

    /** 经销商名称（必填） */
    private String dealer;

    /** 金额（万元，缺省 0） */
    private BigDecimal amount;

    /** 订单日期（必填），yyyy-MM-dd */
    private String date;

    /** sell_order_status 枚举：pending / confirmed / shipped / received（缺省 pending） */
    private String status;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
