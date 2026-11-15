package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 订单变更申请入参（契约 02 卷 §2.3 POST /partner/fulfillment/order/change）。
 *
 * <p>兼容契约 {@code orderId/field/newValue} 与 demo {@code poId/type/after} 两套命名。
 * before 为变更前快照（可选），applicant 缺省取当前登录人展示名。
 */
@Data
public class PartnerOrderChangeCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long poId;
    private Long orderId;
    /** 变更类型 qty/price/delivery（契约 field / demo type） */
    private String type;
    private String field;
    /** 变更前的值（文本快照） */
    private String before;
    /** 变更后的值（契约 newValue / demo after） */
    private String after;
    private String newValue;
    /** 变更原因（必填） */
    private String reason;
    /** 申请人（缺省当前登录人展示名） */
    private String applicant;
}
