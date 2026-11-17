package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 标段列表查询（契约 06 卷 §6.5.1）。20261117-chenweihua：keyword 编号/标题模糊；项目/状态/评标办法过滤。
 */
@Data
@Accessors(chain = true)
public class FeTenderLotQuery {
    private String keyword;
    private Long projectId;
    private String status;
    private String evalMethod;
    private String sort;
    private String orderDirection;
}