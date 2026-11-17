package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 公告列表查询（契约 06 卷 §6.5.1）。20261117-chenweihua：keyword 标题模糊；项目/标段/类型/状态/范围过滤。
 */
@Data
@Accessors(chain = true)
public class FeTenderNoticeQuery {
    private String keyword;
    private Long projectId;
    private Long lotId;
    private String type;
    private String status;
    private String scope;
    private String sort;
    private String orderDirection;
}