package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerReconciliationCmd;
import org.flowengine.partner.application.service.FePartnerReconciliationService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReconciliation;
import org.flowengine.partner.domain.enums.PartnerReconciliationStatusEnum;
import org.flowengine.partner.domain.query.FePartnerReconciliationQuery;
import org.flowengine.partner.domain.repository.FePartnerReconciliationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 对账单应用服务实现（契约 02 卷 §2.1 通用资源 reconciliation / 附录 A.24）。
 *
 * <p>只注入 Repository 端口（00 卷分层铁律）。demo/srm-schema.ts recFields 无必填项
 * （忠实复刻）；recNo 缺省 REC2026+序号，指定则查重；amount 不能为负；
 * status 枚举校验（draft/sent/confirmed/disputed），缺省 draft。
 * 工作流流转（recWf）由前端 PUT 改 status，后端不做状态机守卫（demo 无守卫）。</p>
 *
 * @author flowengine
 */
@Slf4j
@Service("partnerReconciliationService")
@RequiredArgsConstructor
public class FePartnerReconciliationServiceImpl implements FePartnerReconciliationService {

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "对账单不存在或已删除";
    private static final String SCOPE_LABEL = "对账单";

    private final FePartnerReconciliationRepository reconciliationRepository;

    @Override
    public PageResult<FePartnerReconciliation> page(int pageNum, int pageSize, FePartnerReconciliationQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerReconciliationQuery q = query == null ? new FePartnerReconciliationQuery() : query;
        if (StringUtils.isNotBlank(q.getStatus()) && !PartnerReconciliationStatusEnum.isValid(q.getStatus())) {
            throw new ServiceException("对账单状态取值非法：" + q.getStatus());
        }
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return reconciliationRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getRecNo(), q.getSupplier(), q.getPeriod(), q.getStatus(),
                q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerReconciliation detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerReconciliationCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("对账单信息不能为空");
        }
        validateAmount(cmd.getAmount());
        String status = resolveStatus(cmd.getStatus());
        String recNo = StringUtils.isBlank(cmd.getRecNo())
                ? genNo(reconciliationRepository.countByRecNo(null)) : cmd.getRecNo().trim();
        if (reconciliationRepository.countByRecNo(recNo) > 0) {
            throw new ServiceException("对账单号 " + recNo + " 已存在");
        }
        FePartnerReconciliation entity = new FePartnerReconciliation();
        entity.setId(SnowflakeIdUtils.nextId());
        entity.setRecNo(recNo);
        entity.setSupplier(cmd.getSupplier());
        entity.setPeriod(cmd.getPeriod());
        entity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        entity.setStatus(status);
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwner(entity, cmd.getOwnerId(), cmd.getOwnerName(), cmd.getDeptId(), cmd.getDeptName());
        stampCreate(entity);
        reconciliationRepository.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerReconciliationCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("对账单 id 不能为空");
        }
        FePartnerReconciliation entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (StringUtils.isNotBlank(cmd.getRecNo()) && !cmd.getRecNo().trim().equals(entity.getRecNo())) {
            String recNo = cmd.getRecNo().trim();
            if (reconciliationRepository.countByRecNo(recNo) > 0) {
                throw new ServiceException("对账单号 " + recNo + " 已存在");
            }
            entity.setRecNo(recNo);
        }
        if (cmd.getSupplier() != null) {
            entity.setSupplier(cmd.getSupplier());
        }
        if (cmd.getPeriod() != null) {
            entity.setPeriod(cmd.getPeriod());
        }
        if (cmd.getAmount() != null) {
            validateAmount(cmd.getAmount());
            entity.setAmount(cmd.getAmount());
        }
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            entity.setStatus(resolveStatus(cmd.getStatus()));
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (reconciliationRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的对账单");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        reconciliationRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerReconciliation requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("对账单 id 不能为空");
        }
        FePartnerReconciliation entity = reconciliationRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void validateAmount(BigDecimal amount) {
        if (amount != null && amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("对账金额不能为负");
        }
    }

    /** 缺省 draft；非空必须落在枚举内（demo recStatus） */
    private String resolveStatus(String status) {
        if (StringUtils.isBlank(status)) {
            return PartnerReconciliationStatusEnum.DRAFT.getCode();
        }
        String trimmed = status.trim();
        if (!PartnerReconciliationStatusEnum.isValid(trimmed)) {
            throw new ServiceException("对账单状态取值非法：" + status);
        }
        return trimmed;
    }

    private String genNo(int existingCount) {
        return "REC2026" + String.format("%03d", existingCount + 1);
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

    private void fillOwner(FePartnerReconciliation e, Long ownerId, String ownerName, Long deptId, String deptName) {
        e.setOwnerId(ownerId != null ? ownerId : PartnerAudit.userId());
        e.setDeptId(deptId != null ? deptId : PartnerAudit.deptId());
        e.setOwnerName(StringUtils.isNotBlank(ownerName) ? ownerName : PartnerAudit.nickName());
        e.setDeptName(StringUtils.isNotBlank(deptName) ? deptName : PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerReconciliation e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerReconciliation e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}