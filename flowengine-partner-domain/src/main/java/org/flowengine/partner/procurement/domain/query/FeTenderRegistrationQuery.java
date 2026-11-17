package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 报名列表查询（契约 06 卷 §6.5.1）。20261117-chenweihua：项目/标段/供应商/状态/渠道过滤。
 */
@Data
@Accessors(chain = true)
public class FeTenderRegistrationQuery {
    private String keyword;
    private Long projectId;
    private Long lotId;
    private Long supplierId;
    private String status;
    private String channel;
    private String sort;
    private String orderDirection;
}