package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerSalesTargetCmd;
import org.flowengine.partner.application.service.FePartnerSalesTargetService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSalesTarget;
import org.flowengine.partner.domain.query.FePartnerSalesTargetQuery;
import org.flowengine.partner.domain.repository.FePartnerSalesTargetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 销售目标应用服务实现（契约 03 卷通用资源 target / 附录 A.34 + §3.5 achievement，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；必填口径按 DDL NN 列（dealer/period），
 * 金额缺省 0；修改部分更新 + version 乐观锁。
 *
 * <p><b>achievement 口径</b>：按 partnerId+period 过滤后 sum(achieved)/sum(target)，
 * scale 4 HALF_UP；target 合计<=0 返回 0；不 clamp（可超过 1）；partnerId 为空返回 0。</p>
 */
@Slf4j
@Service("partnerSalesTargetService")
@RequiredArgsConstructor
public class FePartnerSalesTargetServiceImpl implements FePartnerSalesTargetService {

    private final FePartnerSalesTargetRepository salesTargetRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "销售目标不存在或已删除";
    private static final String SCOPE_LABEL = "销售目标";

    @Override
    public PageResult<FePartnerSalesTarget> page(int pageNum, int pageSize, FePartnerSalesTargetQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerSalesTargetQuery q = query == null ? new FePartnerSalesTargetQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return salesTargetRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getKeyword(), q.getPeriod(), q.getPartnerId(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerSalesTarget detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerSalesTargetCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("销售目标信息不能为空");
        }
        requireText(cmd.getDealer(), "经销商名称为必填项");
        requireText(cmd.getPeriod(), "期间为必填项");

        FePartnerSalesTarget entity = new FePartnerSalesTarget();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setDealer(cmd.getDealer().trim());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setTarget(cmd.getTarget() == null ? BigDecimal.ZERO : cmd.getTarget());
        entity.setAchieved(cmd.getAchieved() == null ? BigDecimal.ZERO : cmd.getAchieved());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return salesTargetRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerSalesTargetCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("销售目标 id 不能为空");
        }
        FePartnerSalesTarget entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartnerId() != null) {
            entity.setPartnerId(cmd.getPartnerId());
        }
        if (cmd.getDealer() != null) {
            requireText(cmd.getDealer(), "经销商名称为必填项");
            entity.setDealer(cmd.getDealer().trim());
        }
        if (cmd.getPeriod() != null) {
            requireText(cmd.getPeriod(), "期间为必填项");
            entity.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getTarget() != null) {
            entity.setTarget(cmd.getTarget());
        }
        if (cmd.getAchieved() != null) {
            entity.setAchieved(cmd.getAchieved());
        }
        stampUpdate(entity);
        if (salesTargetRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的销售目标");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        salesTargetRepository.deleteByIds(ids);
    }

    @Override
    public BigDecimal achievement(Long partnerId, String period) {
        List<FePartnerSalesTarget> rows = salesTargetRepository.selectByPartnerIdAndPeriod(partnerId, period);
        BigDecimal totalTarget = BigDecimal.ZERO;
        BigDecimal totalAchieved = BigDecimal.ZERO;
        for (FePartnerSalesTarget row : rows) {
            if (row.getTarget() != null) {
                totalTarget = totalTarget.add(row.getTarget());
            }
            if (row.getAchieved() != null) {
                totalAchieved = totalAchieved.add(row.getAchieved());
            }
        }
        if (totalTarget.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return totalAchieved.divide(totalTarget, 4, RoundingMode.HALF_UP);
    }

    // ==================== 私有辅助 ====================

    private FePartnerSalesTarget requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("销售目标 id 不能为空");
        }
        FePartnerSalesTarget entity = salesTargetRepository.selectById(id);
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

    private void fillOwnerFromLogin(FePartnerSalesTarget e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerSalesTarget e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerSalesTarget e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}