package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 价格政策列表查询条件（契约 03 卷通用资源 pricePolicy / 附录 A.36，company 档）。
 * 20261116-chenweihua：价格政策跨分公司统一，无归属列、不做 scope 收敛（豁免理由见服务注释）。
 */
@Data
@Accessors(chain = true)
public class FePartnerPricePolicyQuery {

    /** 关键字：产品名模糊 */
    private String keyword;

    /** 排序字段（白名单：product/factory/wholesale/distribution/retail/minPrice/createTime），非法回退默认序 */
    private String sort;
    /** 排序方向 asc / desc */
    private String orderDirection;
}