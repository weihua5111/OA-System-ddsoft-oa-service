package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerTicketCmd;
import org.flowengine.partner.application.service.FePartnerTicketService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTicket;
import org.flowengine.partner.domain.enums.PartnerTicketPriorityEnum;
import org.flowengine.partner.domain.enums.PartnerTicketStatusEnum;
import org.flowengine.partner.domain.query.FePartnerTicketQuery;
import org.flowengine.partner.domain.repository.FePartnerTicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工单快照应用服务实现（契约 05 卷 §5.1 桥接 ticket / 附录 A.29，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；partner 为伙伴名称文本（非 id 引用）。
 * 必填口径按 DDL NN 列（partner/type/title）；priority 缺省 medium、status 缺省 open、assignee 缺省空串；
 * 修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerTicketService")
@RequiredArgsConstructor
public class FePartnerTicketServiceImpl implements FePartnerTicketService {

    private final FePartnerTicketRepository ticketRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "工单快照不存在或已删除";
    private static final String SCOPE_LABEL = "工单快照";

    @Override
    public PageResult<FePartnerTicket> page(int pageNum, int pageSize, FePartnerTicketQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerTicketQuery q = query == null ? new FePartnerTicketQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return ticketRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerTicket detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerTicketCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("工单快照信息不能为空");
        }
        requireText(cmd.getPartner(), "伙伴名称为必填项");
        requireText(cmd.getType(), "工单类型为必填项");
        requireText(cmd.getTitle(), "工单标题为必填项");
        String priority = StringUtils.isBlank(cmd.getPriority()) ? "medium" : cmd.getPriority().trim();
        requirePriority(priority);
        String status = StringUtils.isBlank(cmd.getStatus()) ? "open" : cmd.getStatus().trim();
        requireStatus(status);

        FePartnerTicket entity = new FePartnerTicket();
        entity.setPartner(cmd.getPartner().trim());
        entity.setType(cmd.getType().trim());
        entity.setTitle(cmd.getTitle().trim());
        entity.setPriority(priority);
        entity.setStatus(status);
        entity.setAssignee(cmd.getAssignee() == null ? "" : cmd.getAssignee().trim());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return ticketRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerTicketCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("工单快照 id 不能为空");
        }
        FePartnerTicket entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartner() != null) {
            requireText(cmd.getPartner(), "伙伴名称为必填项");
            entity.setPartner(cmd.getPartner().trim());
        }
        if (cmd.getType() != null) {
            requireText(cmd.getType(), "工单类型为必填项");
            entity.setType(cmd.getType().trim());
        }
        if (cmd.getTitle() != null) {
            requireText(cmd.getTitle(), "工单标题为必填项");
            entity.setTitle(cmd.getTitle().trim());
        }
        if (cmd.getPriority() != null) {
            requirePriority(cmd.getPriority().trim());
            entity.setPriority(cmd.getPriority().trim());
        }
        if (cmd.getStatus() != null) {
            requireStatus(cmd.getStatus().trim());
            entity.setStatus(cmd.getStatus().trim());
        }
        if (cmd.getAssignee() != null) {
            entity.setAssignee(cmd.getAssignee().trim());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (ticketRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的工单快照");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        ticketRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerTicket requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("工单快照 id 不能为空");
        }
        FePartnerTicket entity = ticketRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requirePriority(String priority) {
        if (!PartnerTicketPriorityEnum.isValid(priority)) {
            throw new ServiceException("工单优先级不正确，应为 high/medium/low");
        }
    }

    private void requireStatus(String status) {
        if (!PartnerTicketStatusEnum.isValid(status)) {
            throw new ServiceException("工单状态不正确，应为 open/assigned/resolved");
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

    private void fillOwnerFromLogin(FePartnerTicket e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerTicket e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerTicket e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}