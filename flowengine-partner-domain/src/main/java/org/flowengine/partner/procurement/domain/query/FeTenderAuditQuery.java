package org.flowengine.partner.procurement.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 流程审计列表查询（契约 06 卷 §6.5.1/§6.10）。20261117-chenweihua：result/action/role 过滤；keyword 操作人/对象模糊。
 */
@Data
@Accessors(chain = true)
public class FeTenderAuditQuery {
    private String keyword;
    private String result;
    private String action;
    private String role;
    private String sort;
    private String orderDirection;
}