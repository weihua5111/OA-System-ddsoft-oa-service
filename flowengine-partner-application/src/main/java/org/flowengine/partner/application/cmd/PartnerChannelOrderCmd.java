package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 渠道下单入参（契约 03 卷 §3.2 POST /partner/authorization/order）。
 * 20261116-chenweihua：orderNo / authId / orderDate / settleStatus 服务端维护；
 * 授权匹配与额度校验走 AuthorizationCalc.checkOrder（与前端同一套口径）。
 */
@Data
public class PartnerChannelOrderCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 下单伙伴 id（必带） */
    private Long partnerId;

    /** 下单区域（必带，须在授权区域内） */
    private String region;

    /** 下单产品线（必带，须在授权产品线内） */
    private String line;

    /** 订单金额（万元，必须大于 0） */
    private BigDecimal amount;
}
