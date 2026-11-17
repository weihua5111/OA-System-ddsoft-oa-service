package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerStockReportCmd;
import org.flowengine.partner.application.service.FePartnerStockReportService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerStockReport;
import org.flowengine.partner.domain.query.FePartnerStockReportQuery;
import org.flowengine.partner.domain.repository.FePartnerStockReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 库存报表应用服务实现（契约 03 卷通用资源 stockReport / 附录 A.40，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；必填口径按 DDL NN 列（dealer/period），
 * 金额缺省 0；health 为比率 0–1（00 卷铁律，越界拦截）；修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerStockReportService")
@RequiredArgsConstructor
public class FePartnerStockReportServiceImpl implements FePartnerStockReportService {

    private final FePartnerStockReportRepository stockReportRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "库存报表不存在或已删除";
    private static final String SCOPE_LABEL = "库存报表";

    @Override
    public PageResult<FePartnerStockReport> page(int pageNum, int pageSize, FePartnerStockReportQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerStockReportQuery q = query == null ? new FePartnerStockReportQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return stockReportRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getKeyword(), q.getPeriod(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerStockReport detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerStockReportCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("库存报表信息不能为空");
        }
        requireText(cmd.getDealer(), "经销商名称为必填项");
        requireText(cmd.getPeriod(), "期间为必填项");
        validateHealth(cmd.getHealth());

        FePartnerStockReport entity = new FePartnerStockReport();
        entity.setDealer(cmd.getDealer().trim());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setStock(cmd.getStock() == null ? BigDecimal.ZERO : cmd.getStock());
        entity.setSlowMoving(cmd.getSlowMoving() == null ? BigDecimal.ZERO : cmd.getSlowMoving());
        entity.setHealth(cmd.getHealth() == null ? BigDecimal.ZERO : cmd.getHealth());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return stockReportRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerStockReportCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("库存报表 id 不能为空");
        }
        FePartnerStockReport entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getDealer() != null) {
            requireText(cmd.getDealer(), "经销商名称为必填项");
            entity.setDealer(cmd.getDealer().trim());
        }
        if (cmd.getPeriod() != null) {
            requireText(cmd.getPeriod(), "期间为必填项");
            entity.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getStock() != null) {
            entity.setStock(cmd.getStock());
        }
        if (cmd.getSlowMoving() != null) {
            entity.setSlowMoving(cmd.getSlowMoving());
        }
        if (cmd.getHealth() != null) {
            validateHealth(cmd.getHealth());
            entity.setHealth(cmd.getHealth());
        }
        stampUpdate(entity);
        if (stockReportRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的库存报表");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        stockReportRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerStockReport requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("库存报表 id 不能为空");
        }
        FePartnerStockReport entity = stockReportRepository.selectById(id);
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

    private void validateHealth(BigDecimal health) {
        if (health != null && (health.compareTo(BigDecimal.ZERO) < 0 || health.compareTo(BigDecimal.ONE) > 0)) {
            throw new ServiceException("库存健康度须在 0 ~ 1 之间");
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

    private void fillOwnerFromLogin(FePartnerStockReport e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerStockReport e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerStockReport e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}