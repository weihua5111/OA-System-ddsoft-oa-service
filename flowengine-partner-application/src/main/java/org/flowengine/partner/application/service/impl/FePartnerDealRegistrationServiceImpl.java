package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerDealRegistrationCmd;
import org.flowengine.partner.application.service.FePartnerDealRegistrationService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerDealRegistration;
import org.flowengine.partner.domain.enums.PartnerDealRegStatusEnum;
import org.flowengine.partner.domain.query.FePartnerDealRegistrationQuery;
import org.flowengine.partner.domain.repository.FePartnerDealRegistrationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 商机报备快照应用服务实现（契约 05 卷 §5.1 桥接 dealReg / 附录 A.44，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；partner/customer/project 为名称文本（非 id 引用）。
 * 必填口径按 DDL NN 列（partner/customer/project）；amount 缺省 0；日期可空；status 缺省 protected；
 * 修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerDealRegistrationService")
@RequiredArgsConstructor
public class FePartnerDealRegistrationServiceImpl implements FePartnerDealRegistrationService {

    private final FePartnerDealRegistrationRepository dealRegistrationRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "商机报备不存在或已删除";
    private static final String SCOPE_LABEL = "商机报备";

    @Override
    public PageResult<FePartnerDealRegistration> page(int pageNum, int pageSize, FePartnerDealRegistrationQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerDealRegistrationQuery q = query == null ? new FePartnerDealRegistrationQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return dealRegistrationRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerDealRegistration detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerDealRegistrationCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("商机报备信息不能为空");
        }
        requireText(cmd.getPartner(), "伙伴名称为必填项");
        requireText(cmd.getCustomer(), "客户名称为必填项");
        requireText(cmd.getProject(), "项目名称为必填项");
        String status = StringUtils.isBlank(cmd.getStatus()) ? "protected" : cmd.getStatus().trim();
        requireStatus(status);

        FePartnerDealRegistration entity = new FePartnerDealRegistration();
        entity.setPartner(cmd.getPartner().trim());
        entity.setCustomer(cmd.getCustomer().trim());
        entity.setProject(cmd.getProject().trim());
        entity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        entity.setExpectedDate(cmd.getExpectedDate());
        entity.setProtectUntil(cmd.getProtectUntil());
        entity.setStatus(status);
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return dealRegistrationRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerDealRegistrationCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("商机报备 id 不能为空");
        }
        FePartnerDealRegistration entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartner() != null) {
            requireText(cmd.getPartner(), "伙伴名称为必填项");
            entity.setPartner(cmd.getPartner().trim());
        }
        if (cmd.getCustomer() != null) {
            requireText(cmd.getCustomer(), "客户名称为必填项");
            entity.setCustomer(cmd.getCustomer().trim());
        }
        if (cmd.getProject() != null) {
            requireText(cmd.getProject(), "项目名称为必填项");
            entity.setProject(cmd.getProject().trim());
        }
        if (cmd.getAmount() != null) {
            entity.setAmount(cmd.getAmount());
        }
        if (cmd.getExpectedDate() != null) {
            entity.setExpectedDate(cmd.getExpectedDate());
        }
        if (cmd.getProtectUntil() != null) {
            entity.setProtectUntil(cmd.getProtectUntil());
        }
        if (cmd.getStatus() != null) {
            requireStatus(cmd.getStatus().trim());
            entity.setStatus(cmd.getStatus().trim());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (dealRegistrationRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的商机报备");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        dealRegistrationRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerDealRegistration requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("商机报备 id 不能为空");
        }
        FePartnerDealRegistration entity = dealRegistrationRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireStatus(String status) {
        if (!PartnerDealRegStatusEnum.isValid(status)) {
            throw new ServiceException("商机报备状态不正确，应为 protected/expired/conflict/won");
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

    private void fillOwnerFromLogin(FePartnerDealRegistration e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerDealRegistration e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerDealRegistration e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}