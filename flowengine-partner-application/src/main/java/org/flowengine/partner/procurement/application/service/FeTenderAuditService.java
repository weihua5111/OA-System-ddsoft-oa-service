package org.flowengine.partner.procurement.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.query.FeTenderAuditQuery;

/**
 * 流程审计应用服务（契约 06 卷 §6.10 只读；审计只增不改不删，写入在各动作服务）。20261117-chenweihua。
 */
public interface FeTenderAuditService {

    PageResult<FeTenderAudit> pageAudit(int pageNum, int pageSize, FeTenderAuditQuery query);
}