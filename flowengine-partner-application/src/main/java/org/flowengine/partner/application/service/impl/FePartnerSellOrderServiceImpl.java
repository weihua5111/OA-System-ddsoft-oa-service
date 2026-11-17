package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerSellOrderCmd;
import org.flowengine.partner.application.service.FePartnerSellOrderService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSellOrder;
import org.flowengine.partner.domain.enums.PartnerSellOrderStatusEnum;
import org.flowengine.partner.domain.query.FePartnerSellOrderQuery;
import org.flowengine.partner.domain.repository.FePartnerSellOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 销售订单应用服务实现（契约 03 卷通用资源 sellOrder / 附录 A.39，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；桥接简化形状，与专项渠道订单
 * （authorization/order）是两个资源。必填口径按 DDL NN 列（orderNo/dealer/date），
 * 金额缺省 0、status 缺省 pending；修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerSellOrderService")
@RequiredArgsConstructor
public class FePartnerSellOrderServiceImpl implements FePartnerSellOrderService {

    private final FePartnerSellOrderRepository sellOrderRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "销售订单不存在或已删除";
    private static final String SCOPE_LABEL = "销售订单";

    @Override
    public PageResult<FePartnerSellOrder> page(int pageNum, int pageSize, FePartnerSellOrderQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerSellOrderQuery q = query == null ? new FePartnerSellOrderQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return sellOrderRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getKeyword(), q.getStatus(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerSellOrder detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerSellOrderCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("销售订单信息不能为空");
        }
        requireText(cmd.getOrderNo(), "订单号为必填项");
        requireText(cmd.getDealer(), "经销商名称为必填项");
        requireText(cmd.getDate(), "订单日期为必填项");
        String status = StringUtils.isBlank(cmd.getStatus())
                ? PartnerSellOrderStatusEnum.PENDING.getCode() : cmd.getStatus().trim();
        validateStatus(status);

        FePartnerSellOrder entity = new FePartnerSellOrder();
        entity.setOrderNo(cmd.getOrderNo().trim());
        entity.setDealer(cmd.getDealer().trim());
        entity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        entity.setDate(cmd.getDate().trim());
        entity.setStatus(status);
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return sellOrderRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerSellOrderCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("销售订单 id 不能为空");
        }
        FePartnerSellOrder entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getOrderNo() != null) {
            requireText(cmd.getOrderNo(), "订单号为必填项");
            entity.setOrderNo(cmd.getOrderNo().trim());
        }
        if (cmd.getDealer() != null) {
            requireText(cmd.getDealer(), "经销商名称为必填项");
            entity.setDealer(cmd.getDealer().trim());
        }
        if (cmd.getAmount() != null) {
            entity.setAmount(cmd.getAmount());
        }
        if (cmd.getDate() != null) {
            requireText(cmd.getDate(), "订单日期为必填项");
            entity.setDate(cmd.getDate().trim());
        }
        if (cmd.getStatus() != null) {
            String status = StringUtils.isBlank(cmd.getStatus())
                    ? PartnerSellOrderStatusEnum.PENDING.getCode() : cmd.getStatus().trim();
            validateStatus(status);
            entity.setStatus(status);
        }
        stampUpdate(entity);
        if (sellOrderRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的销售订单");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        sellOrderRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerSellOrder requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("销售订单 id 不能为空");
        }
        FePartnerSellOrder entity = sellOrderRepository.selectById(id);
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

    private void validateStatus(String status) {
        if (!PartnerSellOrderStatusEnum.isValid(status)) {
            throw new ServiceException("订单状态非法");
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

    private void fillOwnerFromLogin(FePartnerSellOrder e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerSellOrder e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerSellOrder e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}