package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.FeTenderAuditService;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.query.FeTenderAuditQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderAuditRepository;
import org.springframework.stereotype.Service;

/**
 * 流程审计应用服务实现（契约 06 卷 §6.10 只读投影）。20261117-chenweihua：只注入 Repository 端口。
 */
@Slf4j
@Service("tenderAuditService")
@RequiredArgsConstructor
public class FeTenderAuditServiceImpl implements FeTenderAuditService {

    private final FeTenderAuditRepository auditRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FeTenderAudit> pageAudit(int pageNum, int pageSize, FeTenderAuditQuery query) {
        return auditRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FeTenderAuditQuery() : query);
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}