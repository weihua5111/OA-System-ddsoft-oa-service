package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerRebateSettlementCmd;
import org.flowengine.partner.application.service.FePartnerRebateSettlementService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRebateSettlement;
import org.flowengine.partner.domain.enums.PartnerRebateSettlementStatusEnum;
import org.flowengine.partner.domain.query.FePartnerRebateSettlementQuery;
import org.flowengine.partner.domain.repository.FePartnerRebateSettlementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 返利结算应用服务实现（契约 04 卷通用资源 rebateSettlement / 附录 A.38，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；policy 为政策名称文本（非 id 引用），base 为结算基数。
 * 必填口径按 DDL NN 列（dealer/policy/period）；金额/比率缺省 0；status 缺省 calc；
 * 修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerRebateSettlementService")
@RequiredArgsConstructor
public class FePartnerRebateSettlementServiceImpl implements FePartnerRebateSettlementService {

    private final FePartnerRebateSettlementRepository rebateSettlementRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "返利结算不存在或已删除";
    private static final String SCOPE_LABEL = "返利结算";

    @Override
    public PageResult<FePartnerRebateSettlement> page(int pageNum, int pageSize, FePartnerRebateSettlementQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerRebateSettlementQuery q = query == null ? new FePartnerRebateSettlementQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return rebateSettlementRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerRebateSettlement detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerRebateSettlementCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("返利结算信息不能为空");
        }
        requireText(cmd.getDealer(), "经销商名称为必填项");
        requireText(cmd.getPolicy(), "政策名称为必填项");
        requireText(cmd.getPeriod(), "结算期间为必填项");
        String status = StringUtils.isBlank(cmd.getStatus()) ? "calc" : cmd.getStatus().trim();
        requireStatus(status);

        FePartnerRebateSettlement entity = new FePartnerRebateSettlement();
        entity.setDealer(cmd.getDealer().trim());
        entity.setPolicy(cmd.getPolicy().trim());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setBase(cmd.getBase() == null ? BigDecimal.ZERO : cmd.getBase());
        entity.setRate(cmd.getRate() == null ? BigDecimal.ZERO : cmd.getRate());
        entity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        entity.setStatus(status);
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return rebateSettlementRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerRebateSettlementCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("返利结算 id 不能为空");
        }
        FePartnerRebateSettlement entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getDealer() != null) {
            requireText(cmd.getDealer(), "经销商名称为必填项");
            entity.setDealer(cmd.getDealer().trim());
        }
        if (cmd.getPolicy() != null) {
            requireText(cmd.getPolicy(), "政策名称为必填项");
            entity.setPolicy(cmd.getPolicy().trim());
        }
        if (cmd.getPeriod() != null) {
            requireText(cmd.getPeriod(), "结算期间为必填项");
            entity.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getBase() != null) {
            entity.setBase(cmd.getBase());
        }
        if (cmd.getRate() != null) {
            entity.setRate(cmd.getRate());
        }
        if (cmd.getAmount() != null) {
            entity.setAmount(cmd.getAmount());
        }
        if (cmd.getStatus() != null) {
            requireStatus(cmd.getStatus().trim());
            entity.setStatus(cmd.getStatus().trim());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (rebateSettlementRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的返利结算");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        rebateSettlementRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerRebateSettlement requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("返利结算 id 不能为空");
        }
        FePartnerRebateSettlement entity = rebateSettlementRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireStatus(String status) {
        if (!PartnerRebateSettlementStatusEnum.isValid(status)) {
            throw new ServiceException("返利结算状态不正确，应为 calc/confirmed/paid");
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

    private void fillOwnerFromLogin(FePartnerRebateSettlement e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerRebateSettlement e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerRebateSettlement e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}