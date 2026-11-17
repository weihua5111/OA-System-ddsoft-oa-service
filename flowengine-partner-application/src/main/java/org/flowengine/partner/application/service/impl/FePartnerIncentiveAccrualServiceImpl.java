package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerIncentiveAccrualCmd;
import org.flowengine.partner.application.service.FePartnerIncentiveAccrualService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentiveAccrual;
import org.flowengine.partner.domain.enums.PartnerAccrualPayoutStatusEnum;
import org.flowengine.partner.domain.enums.PartnerPayoutTypeEnum;
import org.flowengine.partner.domain.query.FePartnerIncentiveAccrualQuery;
import org.flowengine.partner.domain.repository.FePartnerIncentiveAccrualRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 激励计提台账应用服务实现（契约 04 卷专项族 incentive / 附录 A.51，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；通用 CRUD 为运维修正口径，
 * 计提生成/确认/兑现走 FePartnerIncentiveService 专项动作。
 * 必填口径按 DDL NN 列（policyId/partnerId/period/calcTime）；payoutStatus 缺省 accrued、
 * payoutType 缺省 deduct；修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerIncentiveAccrualService")
@RequiredArgsConstructor
public class FePartnerIncentiveAccrualServiceImpl implements FePartnerIncentiveAccrualService {

    private final FePartnerIncentiveAccrualRepository incentiveAccrualRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "激励计提不存在或已删除";
    private static final String SCOPE_LABEL = "激励计提";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public PageResult<FePartnerIncentiveAccrual> page(int pageNum, int pageSize, FePartnerIncentiveAccrualQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerIncentiveAccrualQuery q = query == null ? new FePartnerIncentiveAccrualQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return incentiveAccrualRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerIncentiveAccrual detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerIncentiveAccrualCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("激励计提信息不能为空");
        }
        if (cmd.getPolicyId() == null) {
            throw new ServiceException("请选择激励政策");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请选择伙伴");
        }
        requireText(cmd.getPeriod(), "计提期间为必填项");
        requireText(cmd.getCalcTime(), "计提日期为必填项");
        requireDate(cmd.getCalcTime(), "计提日期");
        String payoutStatus = StringUtils.isBlank(cmd.getPayoutStatus()) ? "accrued" : cmd.getPayoutStatus().trim();
        requirePayoutStatus(payoutStatus);
        String payoutType = StringUtils.isBlank(cmd.getPayoutType()) ? "deduct" : cmd.getPayoutType().trim();
        requirePayoutType(payoutType);

        FePartnerIncentiveAccrual entity = new FePartnerIncentiveAccrual();
        entity.setPolicyId(cmd.getPolicyId());
        entity.setPartnerId(cmd.getPartnerId());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setBaseAmount(cmd.getBaseAmount() == null ? BigDecimal.ZERO : cmd.getBaseAmount());
        entity.setAccrualAmount(cmd.getAccrualAmount() == null ? BigDecimal.ZERO : cmd.getAccrualAmount());
        entity.setPayoutStatus(payoutStatus);
        entity.setPayoutType(payoutType);
        entity.setCalcTime(cmd.getCalcTime().trim());
        entity.setHitNote(cmd.getHitNote() == null ? "" : cmd.getHitNote());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return incentiveAccrualRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerIncentiveAccrualCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("激励计提 id 不能为空");
        }
        FePartnerIncentiveAccrual entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPolicyId() != null) {
            entity.setPolicyId(cmd.getPolicyId());
        }
        if (cmd.getPartnerId() != null) {
            entity.setPartnerId(cmd.getPartnerId());
        }
        if (cmd.getPeriod() != null) {
            requireText(cmd.getPeriod(), "计提期间为必填项");
            entity.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getBaseAmount() != null) {
            entity.setBaseAmount(cmd.getBaseAmount());
        }
        if (cmd.getAccrualAmount() != null) {
            entity.setAccrualAmount(cmd.getAccrualAmount());
        }
        if (cmd.getPayoutStatus() != null) {
            requirePayoutStatus(cmd.getPayoutStatus().trim());
            entity.setPayoutStatus(cmd.getPayoutStatus().trim());
        }
        if (cmd.getPayoutType() != null) {
            requirePayoutType(cmd.getPayoutType().trim());
            entity.setPayoutType(cmd.getPayoutType().trim());
        }
        if (cmd.getCalcTime() != null) {
            requireText(cmd.getCalcTime(), "计提日期为必填项");
            requireDate(cmd.getCalcTime(), "计提日期");
            entity.setCalcTime(cmd.getCalcTime().trim());
        }
        if (cmd.getHitNote() != null) {
            entity.setHitNote(cmd.getHitNote());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (incentiveAccrualRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的激励计提");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        incentiveAccrualRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerIncentiveAccrual requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("激励计提 id 不能为空");
        }
        FePartnerIncentiveAccrual entity = incentiveAccrualRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requirePayoutStatus(String status) {
        if (!PartnerAccrualPayoutStatusEnum.isValid(status)) {
            throw new ServiceException("兑付状态不正确，应为 accrued/confirmed/paid/deducted");
        }
    }

    private void requirePayoutType(String type) {
        if (!PartnerPayoutTypeEnum.isValid(type)) {
            throw new ServiceException("兑付方式不正确，应为 deduct/cash");
        }
    }

    private void requireDate(String value, String label) {
        try {
            LocalDate.parse(value.trim(), DATE);
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd");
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

    private void fillOwnerFromLogin(FePartnerIncentiveAccrual e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerIncentiveAccrual e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerIncentiveAccrual e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}