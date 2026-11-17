package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 保证金列表查询（契约 06 卷 §6.5.1）。20261117-chenweihua：报名/状态/方式过滤。
 */
@Data
@Accessors(chain = true)
public class FeTenderDepositQuery {
    private String keyword;
    private Long registrationId;
    private String status;
    private String method;
    private String sort;
    private String orderDirection;
}