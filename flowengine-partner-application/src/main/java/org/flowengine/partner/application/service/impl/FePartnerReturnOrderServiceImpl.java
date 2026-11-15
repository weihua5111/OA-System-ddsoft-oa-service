package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerReturnOrderCmd;
import org.flowengine.partner.application.service.FePartnerReturnOrderService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerReturnOrder;
import org.flowengine.partner.domain.enums.PartnerReturnOrderStatusEnum;
import org.flowengine.partner.domain.query.FePartnerReturnOrderQuery;
import org.flowengine.partner.domain.repository.FePartnerReturnOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 采购退货单应用服务实现（契约 02 卷 §2.1 通用资源 returnOrder / 附录 A.28）。
 *
 * <p>只注入 Repository 端口（00 卷分层铁律）。demo/srm-schema.ts retFields 无必填项
 * （忠实复刻）；retNo 缺省 RET2026+序号，指定则查重；amount 不能为负；
 * status 枚举校验（apply/approved/refunded），缺省 apply。
 * 工作流流转（retWf）由前端 PUT 改 status，后端不做状态机守卫（demo 无守卫）。</p>
 *
 * @author flowengine
 */
@Slf4j
@Service("partnerReturnOrderService")
@RequiredArgsConstructor
public class FePartnerReturnOrderServiceImpl implements FePartnerReturnOrderService {

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "退货单不存在或已删除";
    private static final String SCOPE_LABEL = "退货单";

    private final FePartnerReturnOrderRepository returnOrderRepository;

    @Override
    public PageResult<FePartnerReturnOrder> page(int pageNum, int pageSize, FePartnerReturnOrderQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerReturnOrderQuery q = query == null ? new FePartnerReturnOrderQuery() : query;
        if (StringUtils.isNotBlank(q.getStatus()) && !PartnerReturnOrderStatusEnum.isValid(q.getStatus())) {
            throw new ServiceException("退货单状态取值非法：" + q.getStatus());
        }
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return returnOrderRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getRetNo(), q.getPoNo(), q.getSupplier(), q.getStatus(),
                q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerReturnOrder detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerReturnOrderCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("退货单信息不能为空");
        }
        validateAmount(cmd.getAmount());
        String status = resolveStatus(cmd.getStatus());
        String retNo = StringUtils.isBlank(cmd.getRetNo())
                ? genNo(returnOrderRepository.countByRetNo(null)) : cmd.getRetNo().trim();
        if (returnOrderRepository.countByRetNo(retNo) > 0) {
            throw new ServiceException("退货单号 " + retNo + " 已存在");
        }
        FePartnerReturnOrder entity = new FePartnerReturnOrder();
        entity.setId(SnowflakeIdUtils.nextId());
        entity.setRetNo(retNo);
        entity.setPoNo(cmd.getPoNo());
        entity.setSupplier(cmd.getSupplier());
        entity.setReason(cmd.getReason());
        entity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        entity.setType(cmd.getType());
        entity.setStatus(status);
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwner(entity, cmd.getOwnerId(), cmd.getOwnerName(), cmd.getDeptId(), cmd.getDeptName());
        stampCreate(entity);
        returnOrderRepository.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerReturnOrderCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("退货单 id 不能为空");
        }
        FePartnerReturnOrder entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (StringUtils.isNotBlank(cmd.getRetNo()) && !cmd.getRetNo().trim().equals(entity.getRetNo())) {
            String retNo = cmd.getRetNo().trim();
            if (returnOrderRepository.countByRetNo(retNo) > 0) {
                throw new ServiceException("退货单号 " + retNo + " 已存在");
            }
            entity.setRetNo(retNo);
        }
        if (cmd.getPoNo() != null) {
            entity.setPoNo(cmd.getPoNo());
        }
        if (cmd.getSupplier() != null) {
            entity.setSupplier(cmd.getSupplier());
        }
        if (cmd.getReason() != null) {
            entity.setReason(cmd.getReason());
        }
        if (cmd.getAmount() != null) {
            validateAmount(cmd.getAmount());
            entity.setAmount(cmd.getAmount());
        }
        if (cmd.getType() != null) {
            entity.setType(cmd.getType());
        }
        if (StringUtils.isNotBlank(cmd.getStatus())) {
            entity.setStatus(resolveStatus(cmd.getStatus()));
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (returnOrderRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的退货单");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        returnOrderRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerReturnOrder requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("退货单 id 不能为空");
        }
        FePartnerReturnOrder entity = returnOrderRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void validateAmount(BigDecimal amount) {
        if (amount != null && amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("退货金额不能为负");
        }
    }

    /** 缺省 apply；非空必须落在枚举内（demo retStatus） */
    private String resolveStatus(String status) {
        if (StringUtils.isBlank(status)) {
            return PartnerReturnOrderStatusEnum.APPLY.getCode();
        }
        String trimmed = status.trim();
        if (!PartnerReturnOrderStatusEnum.isValid(trimmed)) {
            throw new ServiceException("退货单状态取值非法：" + status);
        }
        return trimmed;
    }

    private String genNo(int existingCount) {
        return "RET2026" + String.format("%03d", existingCount + 1);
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

    private void fillOwner(FePartnerReturnOrder e, Long ownerId, String ownerName, Long deptId, String deptName) {
        e.setOwnerId(ownerId != null ? ownerId : PartnerAudit.userId());
        e.setDeptId(deptId != null ? deptId : PartnerAudit.deptId());
        e.setOwnerName(StringUtils.isNotBlank(ownerName) ? ownerName : PartnerAudit.nickName());
        e.setDeptName(StringUtils.isNotBlank(deptName) ? deptName : PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerReturnOrder e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerReturnOrder e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}