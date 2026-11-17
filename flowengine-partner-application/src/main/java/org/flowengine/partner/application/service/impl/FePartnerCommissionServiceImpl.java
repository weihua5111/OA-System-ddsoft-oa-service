package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerCommissionCmd;
import org.flowengine.partner.application.service.FePartnerCommissionService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCommission;
import org.flowengine.partner.domain.enums.PartnerCommissionStatusEnum;
import org.flowengine.partner.domain.query.FePartnerCommissionQuery;
import org.flowengine.partner.domain.repository.FePartnerCommissionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 佣金快照应用服务实现（契约 05 卷 §5.1 桥接 commission / 附录 A.45，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；deal 为关联商机名称文本（非 id 引用）。
 * 必填口径按 DDL NN 列（partner/deal）；amount/rate 缺省 0；status 缺省 calc；
 * 修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerCommissionService")
@RequiredArgsConstructor
public class FePartnerCommissionServiceImpl implements FePartnerCommissionService {

    private final FePartnerCommissionRepository commissionRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "佣金快照不存在或已删除";
    private static final String SCOPE_LABEL = "佣金快照";

    @Override
    public PageResult<FePartnerCommission> page(int pageNum, int pageSize, FePartnerCommissionQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerCommissionQuery q = query == null ? new FePartnerCommissionQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return commissionRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerCommission detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerCommissionCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("佣金快照信息不能为空");
        }
        requireText(cmd.getPartner(), "伙伴名称为必填项");
        requireText(cmd.getDeal(), "关联商机为必填项");
        String status = StringUtils.isBlank(cmd.getStatus()) ? "calc" : cmd.getStatus().trim();
        requireStatus(status);

        FePartnerCommission entity = new FePartnerCommission();
        entity.setPartner(cmd.getPartner().trim());
        entity.setDeal(cmd.getDeal().trim());
        entity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        entity.setRate(cmd.getRate() == null ? BigDecimal.ZERO : cmd.getRate());
        entity.setStatus(status);
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return commissionRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerCommissionCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("佣金快照 id 不能为空");
        }
        FePartnerCommission entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartner() != null) {
            requireText(cmd.getPartner(), "伙伴名称为必填项");
            entity.setPartner(cmd.getPartner().trim());
        }
        if (cmd.getDeal() != null) {
            requireText(cmd.getDeal(), "关联商机为必填项");
            entity.setDeal(cmd.getDeal().trim());
        }
        if (cmd.getAmount() != null) {
            entity.setAmount(cmd.getAmount());
        }
        if (cmd.getRate() != null) {
            entity.setRate(cmd.getRate());
        }
        if (cmd.getStatus() != null) {
            requireStatus(cmd.getStatus().trim());
            entity.setStatus(cmd.getStatus().trim());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (commissionRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的佣金快照");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        commissionRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerCommission requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("佣金快照 id 不能为空");
        }
        FePartnerCommission entity = commissionRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireStatus(String status) {
        if (!PartnerCommissionStatusEnum.isValid(status)) {
            throw new ServiceException("佣金状态不正确，应为 calc/approved/paid");
        }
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

    private void fillOwnerFromLogin(FePartnerCommission e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerCommission e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerCommission e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}