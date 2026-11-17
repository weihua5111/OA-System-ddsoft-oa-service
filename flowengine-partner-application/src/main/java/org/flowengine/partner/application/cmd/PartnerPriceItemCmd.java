package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 价盘新建入参（契约 03 卷 §3.4 POST /partner/pricebook，附录 A.100.6）。
 * 20261116-chenweihua：价盘族不建契约外通用 CRUD，本 cmd 只用于新建；
 * status 服务端置 draft，promo 三字段新建时置 null，version 置 1。
 * 价格变更一律走 change / change/review 审批动作，不直接改价。
 */
@Data
public class PartnerPriceItemCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** SKU（必填，价盘内唯一） */
    private String sku;

    /** 产品名称（必填） */
    private String product;

    /** 品类（缺省「未分类」） */
    private String category;

    /** 标准价（万元，必须大于 0） */
    private BigDecimal standardPrice;

    /** 渠道价（万元，必须大于 0，不高于标准价） */
    private BigDecimal channelPrice;

    /** 授权价（万元，必须大于 0，不高于渠道价） */
    private BigDecimal authPrice;

    /** 价盘生效日，yyyy-MM-dd */
    private String effectiveFrom;

    /** 价盘失效日，yyyy-MM-dd（必须晚于生效日） */
    private String effectiveTo;

    /** 绑定的返利政策 id（可空；启用前必须绑定） */
    private Long policyId;
}
