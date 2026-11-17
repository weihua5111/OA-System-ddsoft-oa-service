package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 价盘列表查询条件（契约 03 卷 §3.4 pricebook/list，company 档）。
 * 20261116-chenweihua：价盘跨分公司统一，无归属列、不做 scope 收敛（豁免理由见服务注释）。
 */
@Data
@Accessors(chain = true)
public class FePartnerPriceItemQuery {

    /** 关键字：SKU / 产品名称 模糊 */
    private String keyword;

    /** 品类精确 */
    private String category;

    /** 价盘状态精确：draft / active / expired */
    private String status;

    /** 排序字段（白名单：sku/standardPrice/channelPrice/authPrice/effectiveFrom/effectiveTo/createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 desc */
    private String orderDirection;
}