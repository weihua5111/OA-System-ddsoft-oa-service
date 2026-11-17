package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerStockSnapshotCmd;
import org.flowengine.partner.application.service.FePartnerStockSnapshotService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStockSnapshot;
import org.flowengine.partner.domain.query.FePartnerStockSnapshotQuery;
import org.flowengine.partner.domain.repository.FePartnerStockSnapshotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 库存快照应用服务实现（契约 04 卷通用资源 stockSnapshot / 附录 A.53，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；value 为库存价值（万元，DDL 列 stock_value）；
 * 必填口径按 DDL NN 列（partnerId/period/sku/product）；数量/价值/库龄缺省 0；
 * 修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerStockSnapshotService")
@RequiredArgsConstructor
public class FePartnerStockSnapshotServiceImpl implements FePartnerStockSnapshotService {

    private final FePartnerStockSnapshotRepository stockSnapshotRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "库存快照不存在或已删除";
    private static final String SCOPE_LABEL = "库存快照";

    @Override
    public PageResult<FePartnerStockSnapshot> page(int pageNum, int pageSize, FePartnerStockSnapshotQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerStockSnapshotQuery q = query == null ? new FePartnerStockSnapshotQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return stockSnapshotRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerStockSnapshot detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerStockSnapshotCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("库存快照信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请选择伙伴");
        }
        requireText(cmd.getPeriod(), "期间为必填项");
        requireText(cmd.getSku(), "SKU 为必填项");
        requireText(cmd.getProduct(), "产品名称为必填项");

        FePartnerStockSnapshot entity = new FePartnerStockSnapshot();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setSku(cmd.getSku().trim());
        entity.setProduct(cmd.getProduct().trim());
        entity.setQty(cmd.getQty() == null ? 0 : cmd.getQty());
        entity.setValue(cmd.getValue() == null ? BigDecimal.ZERO : cmd.getValue());
        entity.setAgedDays(cmd.getAgedDays() == null ? 0 : cmd.getAgedDays());
        entity.setChannelLevel(cmd.getChannelLevel() == null ? "" : cmd.getChannelLevel().trim());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return stockSnapshotRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerStockSnapshotCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("库存快照 id 不能为空");
        }
        FePartnerStockSnapshot entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartnerId() != null) {
            entity.setPartnerId(cmd.getPartnerId());
        }
        if (cmd.getPeriod() != null) {
            requireText(cmd.getPeriod(), "期间为必填项");
            entity.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getSku() != null) {
            requireText(cmd.getSku(), "SKU 为必填项");
            entity.setSku(cmd.getSku().trim());
        }
        if (cmd.getProduct() != null) {
            requireText(cmd.getProduct(), "产品名称为必填项");
            entity.setProduct(cmd.getProduct().trim());
        }
        if (cmd.getQty() != null) {
            entity.setQty(cmd.getQty());
        }
        if (cmd.getValue() != null) {
            entity.setValue(cmd.getValue());
        }
        if (cmd.getAgedDays() != null) {
            entity.setAgedDays(cmd.getAgedDays());
        }
        if (cmd.getChannelLevel() != null) {
            entity.setChannelLevel(cmd.getChannelLevel().trim());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (stockSnapshotRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的库存快照");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        stockSnapshotRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerStockSnapshot requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("库存快照 id 不能为空");
        }
        FePartnerStockSnapshot entity = stockSnapshotRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireText(String value, String message) {
        if (StringUtils.isBlank(value)) {
            throw new ServiceException(message);
        }
    }

    private void assertVersion(Integer current, Integer incoming) {
        if (incoming == null || !incoming.equals(current)) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    private int normalizePageNum(int pageNum) {
        return pageNum < 1 ? 1 : pageNum;
    }

    private int normalizePageSize(int pageSize) {
        int size = pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private void fillOwnerFromLogin(FePartnerStockSnapshot e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerStockSnapshot e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerStockSnapshot e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}