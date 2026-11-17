package org.flowengine.partner.procurement.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.query.FeTenderAuditQuery;

import java.util.List;

/**
 * 流程审计仓储端口（契约 06 卷 §6.10）。20261117-chenweihua：只增不改不删 ⇒ 仅 insert + 读。
 * selectAll 供被拦截操作数/监督待办指标。
 */
public interface FeTenderAuditRepository {

    FeTenderAudit selectById(Long id);

    PageResult<FeTenderAudit> selectPage(int pageNum, int pageSize, FeTenderAuditQuery query);

    List<FeTenderAudit> selectAll();

    int insert(FeTenderAudit entity);
}