package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 帮助中心列表查询（契约 06 卷 §6.8）。20261117-chenweihua：keyword 标题模糊。
 */
@Data
@Accessors(chain = true)
public class FeTenderHelpQuery {
    private String keyword;
    private String sort;
    private String orderDirection;
}