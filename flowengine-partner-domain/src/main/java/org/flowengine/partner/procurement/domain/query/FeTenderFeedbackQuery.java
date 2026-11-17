package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 投诉建议列表查询（契约 06 卷 §6.8）。20261117-chenweihua：kind/status 过滤；keyword 标题模糊；默认 at 倒序。
 */
@Data
@Accessors(chain = true)
public class FeTenderFeedbackQuery {
    private String keyword;
    private String kind;
    private String status;
    private String sort;
    private String orderDirection;
}