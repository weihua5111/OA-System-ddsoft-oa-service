package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.FeTenderOpeningService;
import org.flowengine.partner.procurement.domain.entity.FeTenderOpening;
import org.flowengine.partner.procurement.domain.query.FeTenderOpeningQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderOpeningRepository;
import org.springframework.stereotype.Service;

/**
 * 开标记录应用服务实现（契约 06 卷 §6.5.1 只读投影）。20261117-chenweihua：只注入 Repository 端口。
 */
@Slf4j
@Service("tenderOpeningService")
@RequiredArgsConstructor
public class FeTenderOpeningServiceImpl implements FeTenderOpeningService {

    private final FeTenderOpeningRepository openingRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FeTenderOpening> pageOpening(int pageNum, int pageSize, FeTenderOpeningQuery query) {
        return openingRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FeTenderOpeningQuery() : query);
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}