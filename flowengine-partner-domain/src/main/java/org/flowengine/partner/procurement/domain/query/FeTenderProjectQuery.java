package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 招标项目列表查询（契约 06 卷 §6.5.1）。20261117-chenweihua：keyword 编号/名称模糊；分类/方式/状态/组织/年度过滤。
 */
@Data
@Accessors(chain = true)
public class FeTenderProjectQuery {
    private String keyword;
    private String category;
    private String method;
    private String status;
    private String orgId;
    private Integer planYear;
    private String sort;
    private String orderDirection;
}