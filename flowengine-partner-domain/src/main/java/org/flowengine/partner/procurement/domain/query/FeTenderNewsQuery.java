package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 门户资讯列表查询（契约 06 卷 §6.8）。20261117-chenweihua：tag 过滤；keyword 标题模糊；默认 publishAt 倒序。
 */
@Data
@Accessors(chain = true)
public class FeTenderNewsQuery {
    private String keyword;
    private String tag;
    private String sort;
    private String orderDirection;
}