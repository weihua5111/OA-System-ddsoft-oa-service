package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerMdfApplyCmd;
import org.flowengine.partner.application.service.FePartnerMdfApplyService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMdfApply;
import org.flowengine.partner.domain.enums.PartnerMdfStatusEnum;
import org.flowengine.partner.domain.query.FePartnerMdfApplyQuery;
import org.flowengine.partner.domain.repository.FePartnerMdfApplyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * MDF 市场基金申请应用服务实现（契约 04 卷通用资源 mdf / 附录 A.39，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；必填口径按 DDL NN 列（dealer/activity）；
 * 金额缺省 0；status 缺省 apply；修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerMdfApplyService")
@RequiredArgsConstructor
public class FePartnerMdfApplyServiceImpl implements FePartnerMdfApplyService {

    private final FePartnerMdfApplyRepository mdfApplyRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "MDF 申请不存在或已删除";
    private static final String SCOPE_LABEL = "MDF 申请";

    @Override
    public PageResult<FePartnerMdfApply> page(int pageNum, int pageSize, FePartnerMdfApplyQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerMdfApplyQuery q = query == null ? new FePartnerMdfApplyQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return mdfApplyRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerMdfApply detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerMdfApplyCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("MDF 申请信息不能为空");
        }
        requireText(cmd.getDealer(), "经销商名称为必填项");
        requireText(cmd.getActivity(), "活动名称为必填项");
        String status = StringUtils.isBlank(cmd.getStatus()) ? "apply" : cmd.getStatus().trim();
        requireStatus(status);

        FePartnerMdfApply entity = new FePartnerMdfApply();
        entity.setDealer(cmd.getDealer().trim());
        entity.setActivity(cmd.getActivity().trim());
        entity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        entity.setStatus(status);
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return mdfApplyRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerMdfApplyCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("MDF 申请 id 不能为空");
        }
        FePartnerMdfApply entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getDealer() != null) {
            requireText(cmd.getDealer(), "经销商名称为必填项");
            entity.setDealer(cmd.getDealer().trim());
        }
        if (cmd.getActivity() != null) {
            requireText(cmd.getActivity(), "活动名称为必填项");
            entity.setActivity(cmd.getActivity().trim());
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
        if (mdfApplyRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的 MDF 申请");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        mdfApplyRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerMdfApply requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("MDF 申请 id 不能为空");
        }
        FePartnerMdfApply entity = mdfApplyRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireStatus(String status) {
        if (!PartnerMdfStatusEnum.isValid(status)) {
            throw new ServiceException("MDF 申请状态不正确，应为 apply/approved/executed/reimbursed");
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

    private void fillOwnerFromLogin(FePartnerMdfApply e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerMdfApply e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerMdfApply e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}