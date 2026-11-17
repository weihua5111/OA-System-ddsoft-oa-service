package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 开标记录列表查询（契约 06 卷 §6.5.1）。20261117-chenweihua：项目/标段过滤。
 */
@Data
@Accessors(chain = true)
public class FeTenderOpeningQuery {
    private String keyword;
    private Long projectId;
    private Long lotId;
    private String sort;
    private String orderDirection;
}