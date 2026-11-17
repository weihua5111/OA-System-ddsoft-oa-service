package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 评标列表查询（契约 06 卷 §6.5.1）。20261117-chenweihua：项目/标段/状态过滤。
 */
@Data
@Accessors(chain = true)
public class FeTenderEvaluationQuery {
    private String keyword;
    private Long projectId;
    private Long lotId;
    private String status;
    private String sort;
    private String orderDirection;
}