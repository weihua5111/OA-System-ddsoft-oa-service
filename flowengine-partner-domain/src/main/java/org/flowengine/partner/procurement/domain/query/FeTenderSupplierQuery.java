package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 投标供应商列表查询（契约 06 卷 §6.5.1）。20261117-chenweihua：keyword 名称/简称模糊；等级/黑名单/组织类型过滤。
 */
@Data
@Accessors(chain = true)
public class FeTenderSupplierQuery {
    private String keyword;
    private String grade;
    private Boolean blacklisted;
    private String orgType;
    private String sort;
    private String orderDirection;
}