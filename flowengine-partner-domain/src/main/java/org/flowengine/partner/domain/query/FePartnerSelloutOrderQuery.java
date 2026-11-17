package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 终端动销订单列表查询条件（契约 03 卷 §3.3 sellout/list，父伙伴 owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（订单表无归属列）。
 */
@Data
@Accessors(chain = true)
public class FePartnerSelloutOrderQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 门店 id（可选过滤） */
    private Long storeId;

    /** 关键字：订单号 / SKU 模糊 */
    private String keyword;

    /** 订单状态精确：pending / shipped / received / returned */
    private String status;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：orderNo/orderDate/qty/amount/createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 desc */
    private String orderDirection;
}