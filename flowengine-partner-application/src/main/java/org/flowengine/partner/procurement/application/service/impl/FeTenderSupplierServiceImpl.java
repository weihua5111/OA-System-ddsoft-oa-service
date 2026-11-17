package org.flowengine.partner.procurement.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.FeTenderSupplierService;
import org.flowengine.partner.procurement.domain.entity.FeTenderSupplier;
import org.flowengine.partner.procurement.domain.query.FeTenderSupplierQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderSupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 投标供应商应用服务实现（契约 06 卷 §6.5.1/§6.5.3）。20261117-chenweihua：只注入 Repository 端口。
 */
@Slf4j
@Service("tenderSupplierService")
@RequiredArgsConstructor
public class FeTenderSupplierServiceImpl implements FeTenderSupplierService {

    private final FeTenderSupplierRepository supplierRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FeTenderSupplier> pageSupplier(int pageNum, int pageSize, FeTenderSupplierQuery query) {
        return supplierRepository.selectPage(normalizePageNum(pageNum), normalizePageSize(pageSize),
                query == null ? new FeTenderSupplierQuery() : query);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createSupplier(FeTenderSupplier entity) {
        if (entity == null) {
            throw new ServiceException("供应商数据不能为空");
        }
        entity.setCreateBy(PartnerAudit.username());
        entity.setCreateTime(LocalDateTime.now());
        supplierRepository.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSupplier(FeTenderSupplier entity) {
        if (entity == null || entity.getId() == null) {
            throw new ServiceException("供应商数据不能为空");
        }
        entity.setUpdateBy(PartnerAudit.username());
        entity.setUpdateTime(LocalDateTime.now());
        supplierRepository.update(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteSupplier(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        supplierRepository.deleteByIds(ids);
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}