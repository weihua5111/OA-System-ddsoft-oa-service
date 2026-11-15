package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerRequisitionCmd;
import org.flowengine.partner.application.service.FePartnerRequisitionService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerRequisition;
import org.flowengine.partner.domain.enums.PartnerRequisitionStatusEnum;
import org.flowengine.partner.domain.query.FePartnerRequisitionQuery;
import org.flowengine.partner.domain.repository.FePartnerRequisitionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 请购单应用服务实现（契约 02 卷 §2.1 通用资源 requisition / 附录 A.27）。
 *
 * <p>只注入 Repository 端口（00 卷分层铁律）。必填口径以 demo/srm-schema.ts reqFields
 * 的 required 为准（文案「{label}为必填项」，与 PvEntity 表单校验一致）；
 * qty/budget 不能为负；预算万元（00 卷铁律）。reqNo 缺省 REQ2026+序号，指定则查重；
 * status 枚举校验（draft/approved/sourced），缺省 draft。
 * 工作流流转（reqWf）由前端 PUT 改 status，后端不做状态机守卫（demo 无守卫）。</p>
 *
 * @author flowengine
 */
@Slf4j
@Service("partnerRequisitionService")
@RequiredArgsConstructor
public class FePartnerRequisitionServiceImpl implements FePartnerRequisitionService {

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "请购单不存在或已删除";
    private static final String SCOPE_LABEL = "请购单";

    private final FePartnerRequisitionRepository requisitionRepository;

    @Override
    public PageResult<FePartnerRequisition> page(int pageNum, int pageSize, FePartnerRequisitionQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerRequisitionQuery q = query == null ? new FePartnerRequisitionQuery() : query;
        if (StringUtils.isNotBlank(q.getStatus()) && !PartnerRequisitionStatusEnum.isValid(q.getStatus())) {
            throw new ServiceException("请购单状态取值非法：" + q.getStatus());
        }
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return requisitionRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getReqNo(), q.getDept(), q.getMaterial(), q.getStatus(),
                q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerRequisition detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerRequisitionCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("请购单信息不能为空");
        }
        requireText(cmd.getDept(), "需求部门为必填项");
        requireText(cmd.getMaterial(), "物料/服务为必填项");
        if (cmd.getQty() == null) {
            throw new ServiceException("数量为必填项");
        }
        if (cmd.getBudget() == null) {
            throw new ServiceException("预算为必填项");
        }
        requireText(cmd.getNeedDate(), "需求日期为必填项");
        validateQty(cmd.getQty());
        validateBudget(cmd.getBudget());
        String status = resolveStatus(cmd.getStatus());
        String reqNo = StringUtils.isBlank(cmd.getReqNo())
                ? genNo(requisitionRepository.countByReqNo(null)) : cmd.getReqNo().trim();
        if (requisitionRepository.countByReqNo(reqNo) > 0) {
            throw new ServiceException("需求单号 " + reqNo + " 已存在");
        }
        FePartnerRequisition entity = new FePartnerRequisition();
        entity.setId(SnowflakeIdUtils.nextId());
        entity.setReqNo(reqNo);
        entity.setDept(cmd.getDept().trim());
        entity.setMaterial(cmd.getMaterial().trim());
        entity.setQty(cmd.getQty());
        entity.setBudget(cmd.getBudget());
        entity.setNeedDate(cmd.getNeedDate());
        entity.setStatus(status);
        entity.setRequester(cmd.getRequester());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwner(entity, cmd.getOwnerId(), cmd.getOwnerName(), cmd.getDeptId(), cmd.getDeptName());
        stampCreate(entity);
        requisitionRepository.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerRequisitionCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("请购单 id 不能为空");
        }
        FePartnerRequisition entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (StringUtils.isNotBlank(cmd.getReqNo()) && !cmd.getReqNo().trim().equals(entity.getReqNo())) {
            String reqNo = cmd.getReqNo().trim();
            if (requisitionRepository.countByReqNo(reqNo) > 0) {
                throw new ServiceException("需求单号 " + reqNo + " 已存在");
            }
            entity.setReqNo(reqNo);
        }
        if (cmd.getDept() != null) {
            requireText(cmd.getDept(), "需求部门为必填项");
            entity.setDept(cmd.getDept().trim());
        }
        if (cmd.getMaterial() != null) {
            requireText(cmd.getMaterial(), "物料/服务为必填项");
            entity.setMaterial(cmd.getMaterial().trim());
        }
        if (cmd.getQty() != null) {
            validateQty(cmd.getQty());
            entity.setQty(cmd.getQty());
        }
        if (cmd.getBudget() != null) {
            validateBudget(cmd.getBudget());
            entity.setBudget(cmd.getBudget());
        }
        if (StringUtils.isNotBlank(cmd.getNeedDate())) {
            entity.setNeedDate(cmd.getNeedDate());
        }
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            entity.setStatus(resolveStatus(cmd.getStatus()));
        }
        if (cmd.getRequester() != null) {
            entity.setRequester(cmd.getRequester());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (requisitionRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的请购单");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        requisitionRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerRequisition requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("请购单 id 不能为空");
        }
        FePartnerRequisition entity = requisitionRepository.selectById(id);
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

    private void validateQty(BigDecimal qty) {
        if (qty.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("数量不能为负");
        }
    }

    private void validateBudget(BigDecimal budget) {
        if (budget.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("预算不能为负");
        }
    }

    /** 缺省 draft；非空必须落在枚举内（demo reqStatus） */
    private String resolveStatus(String status) {
        if (StringUtils.isBlank(status)) {
            return PartnerRequisitionStatusEnum.DRAFT.getCode();
        }
        String trimmed = status.trim();
        if (!PartnerRequisitionStatusEnum.isValid(trimmed)) {
            throw new ServiceException("请购单状态取值非法：" + status);
        }
        return trimmed;
    }

    private String genNo(int existingCount) {
        return "REQ2026" + String.format("%03d", existingCount + 1);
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

    private void fillOwner(FePartnerRequisition e, Long ownerId, String ownerName, Long deptId, String deptName) {
        e.setOwnerId(ownerId != null ? ownerId : PartnerAudit.userId());
        e.setDeptId(deptId != null ? deptId : PartnerAudit.deptId());
        e.setOwnerName(StringUtils.isNotBlank(ownerName) ? ownerName : PartnerAudit.nickName());
        e.setDeptName(StringUtils.isNotBlank(deptName) ? deptName : PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerRequisition e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerRequisition e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}