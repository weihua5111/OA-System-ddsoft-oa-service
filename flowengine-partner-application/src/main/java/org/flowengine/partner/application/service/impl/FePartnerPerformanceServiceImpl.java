package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerPerformanceCmd;
import org.flowengine.partner.application.service.FePartnerPerformanceService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPerformance;
import org.flowengine.partner.domain.query.FePartnerPerformanceQuery;
import org.flowengine.partner.domain.repository.FePartnerPerformanceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 绩效快照应用服务实现（契约 05 卷 §5.1 桥接 performance / 附录 A.31，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；supplier 为供应商名称文本（非 id 引用）。
 * 必填口径按 DDL NN 列（supplier）；Q/C/D/S/total/trend 缺省 0；grade 缺省空串；
 * 修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerPerformanceService")
@RequiredArgsConstructor
public class FePartnerPerformanceServiceImpl implements FePartnerPerformanceService {

    private final FePartnerPerformanceRepository performanceRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "绩效快照不存在或已删除";
    private static final String SCOPE_LABEL = "绩效快照";

    @Override
    public PageResult<FePartnerPerformance> page(int pageNum, int pageSize, FePartnerPerformanceQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerPerformanceQuery q = query == null ? new FePartnerPerformanceQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return performanceRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerPerformance detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerPerformanceCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("绩效快照信息不能为空");
        }
        requireText(cmd.getSupplier(), "供应商名称为必填项");

        FePartnerPerformance entity = new FePartnerPerformance();
        entity.setSupplier(cmd.getSupplier().trim());
        entity.setQ(cmd.getQ() == null ? BigDecimal.ZERO : cmd.getQ());
        entity.setC(cmd.getC() == null ? BigDecimal.ZERO : cmd.getC());
        entity.setD(cmd.getD() == null ? BigDecimal.ZERO : cmd.getD());
        entity.setS(cmd.getS() == null ? BigDecimal.ZERO : cmd.getS());
        entity.setTotal(cmd.getTotal() == null ? BigDecimal.ZERO : cmd.getTotal());
        entity.setGrade(cmd.getGrade() == null ? "" : cmd.getGrade().trim());
        entity.setTrend(cmd.getTrend() == null ? BigDecimal.ZERO : cmd.getTrend());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return performanceRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerPerformanceCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("绩效快照 id 不能为空");
        }
        FePartnerPerformance entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getSupplier() != null) {
            requireText(cmd.getSupplier(), "供应商名称为必填项");
            entity.setSupplier(cmd.getSupplier().trim());
        }
        if (cmd.getQ() != null) {
            entity.setQ(cmd.getQ());
        }
        if (cmd.getC() != null) {
            entity.setC(cmd.getC());
        }
        if (cmd.getD() != null) {
            entity.setD(cmd.getD());
        }
        if (cmd.getS() != null) {
            entity.setS(cmd.getS());
        }
        if (cmd.getTotal() != null) {
            entity.setTotal(cmd.getTotal());
        }
        if (cmd.getGrade() != null) {
            entity.setGrade(cmd.getGrade().trim());
        }
        if (cmd.getTrend() != null) {
            entity.setTrend(cmd.getTrend());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (performanceRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的绩效快照");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        performanceRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerPerformance requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("绩效快照 id 不能为空");
        }
        FePartnerPerformance entity = performanceRepository.selectById(id);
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

    private void fillOwnerFromLogin(FePartnerPerformance e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerPerformance e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPerformance e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}