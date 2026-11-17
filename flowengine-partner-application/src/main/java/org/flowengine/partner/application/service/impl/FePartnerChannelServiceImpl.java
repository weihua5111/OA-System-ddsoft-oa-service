package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerSelloutActionCmd;
import org.flowengine.partner.application.cmd.PartnerSelloutCmd;
import org.flowengine.partner.application.cmd.PartnerStoreCloseCmd;
import org.flowengine.partner.application.cmd.PartnerStoreExpandCmd;
import org.flowengine.partner.application.service.FePartnerChannelService;
import org.flowengine.partner.application.support.ChannelCalc;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerJsonText;
import org.flowengine.partner.application.support.PartnerScopeGuard;
import org.flowengine.partner.application.support.PartnerSubResourceScope;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerPosMonthly;
import org.flowengine.partner.domain.entity.FePartnerSelloutOrder;
import org.flowengine.partner.domain.entity.FePartnerTerminalStore;
import org.flowengine.partner.domain.enums.PartnerSelloutStatusEnum;
import org.flowengine.partner.domain.enums.PartnerStoreStatusEnum;
import org.flowengine.partner.domain.query.FePartnerPosMonthlyQuery;
import org.flowengine.partner.domain.query.FePartnerSelloutOrderQuery;
import org.flowengine.partner.domain.query.FePartnerTerminalStoreQuery;
import org.flowengine.partner.domain.repository.FePartnerPosMonthlyRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceItemRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.domain.repository.FePartnerSelloutOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerTerminalStoreRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 渠道门店与报单应用服务实现（契约 03 卷 §3.3 专项族 channel）。
 * 20261116-chenweihua：只注入 Repository 端口；demo/channel.ts 守卫序与文案逐字复刻。
 *
 * <p><b>归属</b>：父伙伴 owner 档子资源（门店/报单/POS 表无 owner 列），
 * 列表经 {@link PartnerSubResourceScope} 收敛，单条操作走 {@link PartnerScopeGuard#assertScope}。
 *
 * <p><b>门店主数据</b>：契约无门店 create/update/delete 端点，门店由运维导入；
 * 本服务只承接 list 与动作。SKU 校验跨域查价盘表（注入 {@link FePartnerPriceItemRepository}）。
 *
 * <p><b>报单副作用</b>：创建成功维护门店 lastOrderAt=今天；退货回写当月 POS returns
 * （(partner_id, month) 部分唯一，无行则建 sellIn=0/sellOut=0/returns=金额）。
 */
@Slf4j
@Service("partnerChannelService")
@RequiredArgsConstructor
public class FePartnerChannelServiceImpl implements FePartnerChannelService {

    private final FePartnerTerminalStoreRepository terminalStoreRepository;
    private final FePartnerSelloutOrderRepository selloutOrderRepository;
    private final FePartnerPosMonthlyRepository posMonthlyRepository;
    private final FePartnerPriceItemRepository priceItemRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String ORDER_NOT_FOUND = "终端订单不存在或已删除";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DAY_COMPACT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM");

    // ==================== 列表 ====================

    @Override
    public PageResult<FePartnerTerminalStore> storePage(int pageNum, int pageSize, FePartnerTerminalStoreQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerTerminalStoreQuery effective = query == null ? new FePartnerTerminalStoreQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return terminalStoreRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public PageResult<FePartnerSelloutOrder> selloutPage(int pageNum, int pageSize, FePartnerSelloutOrderQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerSelloutOrderQuery effective = query == null ? new FePartnerSelloutOrderQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return selloutOrderRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    @Override
    public PageResult<FePartnerPosMonthly> posPage(int pageNum, int pageSize, FePartnerPosMonthlyQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerPosMonthlyQuery effective = query == null ? new FePartnerPosMonthlyQuery() : query;
        List<Long> scopePartnerIds = PartnerSubResourceScope.accessiblePartnerIds(
                effective.getScope(), partnerRepository);
        if (scopePartnerIds != null && scopePartnerIds.isEmpty()) {
            return PageResult.empty(num, size);
        }
        return posMonthlyRepository.selectPage(num, size, effective, scopePartnerIds);
    }

    // ==================== 终端报单 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String createSellout(PartnerSelloutCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("终端报单信息不能为空");
        }
        if (cmd.getPartnerId() == null || cmd.getStoreId() == null) {
            throw new ServiceException("请先选择伙伴与终端门店");
        }
        FePartner parent = partnerRepository.selectById(cmd.getPartnerId());
        PartnerScopeGuard.assertScope(parent);

        FePartnerTerminalStore store = terminalStoreRepository.selectById(cmd.getStoreId());
        List<String> storeLines = store == null ? List.of() : PartnerJsonText.readStringList(store.getLines());
        String sku = cmd.getSku() == null ? null : cmd.getSku().trim();
        String line = cmd.getLine() == null ? "" : cmd.getLine().trim();
        boolean skuInPricebook = StringUtils.isNotBlank(sku) && priceItemRepository.selectBySku(sku) != null;
        // demo 的 undefined 不判；后端新建把 null 归一为 0，命中「必须大于 0」
        BigDecimal qty = cmd.getQty() == null ? BigDecimal.ZERO : cmd.getQty();
        BigDecimal amount = cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount();
        List<String> issues = ChannelCalc.checkSellout(store, storeLines, cmd.getPartnerId(),
                line, sku, skuInPricebook, qty, amount);
        if (!issues.isEmpty()) {
            throw new ServiceException("下单被拦截：" + String.join("；", issues));
        }

        String today = LocalDate.now().format(DATE);
        FePartnerSelloutOrder order = new FePartnerSelloutOrder();
        order.setOrderNo(nextOrderNo());
        order.setPartnerId(cmd.getPartnerId());
        order.setStoreId(cmd.getStoreId());
        order.setSku(sku);
        order.setLine(line);
        order.setQty(qty);
        order.setAmount(amount);
        order.setOrderDate(today);
        order.setStatus(PartnerSelloutStatusEnum.PENDING.getCode());
        order.setDelFlag(FLAG_OFF);
        order.setVersion(1);
        stampCreate(order);
        selloutOrderRepository.insert(order);

        store.setLastOrderAt(today);
        stampUpdate(store);
        if (terminalStoreRepository.update(store) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "终端订单已创建，待发货";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String ship(PartnerSelloutActionCmd cmd) {
        FePartnerSelloutOrder order = requireOrderInScope(cmd);
        if (!PartnerSelloutStatusEnum.PENDING.getCode().equals(order.getStatus())) {
            throw new ServiceException("只有待发货的订单可以发货");
        }
        order.setStatus(PartnerSelloutStatusEnum.SHIPPED.getCode());
        stampUpdate(order);
        if (selloutOrderRepository.update(order) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "订单 " + order.getOrderNo() + " 已发货";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String receive(PartnerSelloutActionCmd cmd) {
        FePartnerSelloutOrder order = requireOrderInScope(cmd);
        if (!PartnerSelloutStatusEnum.SHIPPED.getCode().equals(order.getStatus())) {
            throw new ServiceException("只有已发货的订单可以签收");
        }
        order.setStatus(PartnerSelloutStatusEnum.RECEIVED.getCode());
        stampUpdate(order);
        if (selloutOrderRepository.update(order) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "订单 " + order.getOrderNo() + " 已签收";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String returnOrder(PartnerSelloutActionCmd cmd) {
        FePartnerSelloutOrder order = requireOrderInScope(cmd);
        if (!PartnerSelloutStatusEnum.RECEIVED.getCode().equals(order.getStatus())) {
            throw new ServiceException("只有已签收的订单可以退货");
        }
        if (cmd == null || StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写退货原因，动销口径要能追溯");
        }
        order.setStatus(PartnerSelloutStatusEnum.RETURNED.getCode());
        order.setReturnReason(cmd.getReason().trim());
        stampUpdate(order);
        if (selloutOrderRepository.update(order) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        addMonthlyReturns(order.getPartnerId(), order.getAmount() == null ? BigDecimal.ZERO : order.getAmount());
        return "订单 " + order.getOrderNo() + " 已退货，动销与退货率将同步更新";
    }

    // ==================== 门店动作 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String expand(Long storeId, PartnerStoreExpandCmd cmd) {
        FePartnerTerminalStore store = requireStoreInScope(storeId);
        if (PartnerStoreStatusEnum.CLOSED.getCode().equals(store.getStatus())) {
            throw new ServiceException("已闭店门店不能扩铺，请先重新开店");
        }
        if (cmd == null || StringUtils.isBlank(cmd.getLine())) {
            throw new ServiceException("请选择要铺货的产品线");
        }
        String line = cmd.getLine().trim();
        List<String> lines = PartnerJsonText.readStringList(store.getLines());
        if (lines.contains(line)) {
            throw new ServiceException("产品线「" + line + "」已铺货，无需重复扩铺");
        }
        int target = store.getTargetSkus() == null ? 0 : store.getTargetSkus();
        int covered = store.getCoveredSkus() == null ? 0 : store.getCoveredSkus();
        int newCovered = ChannelCalc.expandedCoveredSkus(covered, target);
        lines.add(line);
        store.setLines(PartnerJsonText.writeStringList(lines));
        store.setCoveredSkus(newCovered);
        stampUpdate(store);
        if (terminalStoreRepository.update(store) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "「" + store.getName() + "」已铺货「" + line + "」，铺货率提升至 "
                + ChannelCalc.coveragePercent(newCovered, target) + "%";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String close(PartnerStoreCloseCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("门店 id 不能为空");
        }
        FePartnerTerminalStore store = terminalStoreRepository.selectById(cmd.getId());
        if (store == null || PartnerStoreStatusEnum.CLOSED.getCode().equals(store.getStatus())) {
            throw new ServiceException("该门店已闭店或不存在");
        }
        assertParentScope(store.getPartnerId());
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写闭店原因，渠道结构要能追溯");
        }
        store.setStatus(PartnerStoreStatusEnum.CLOSED.getCode());
        store.setCloseReason(cmd.getReason().trim());
        stampUpdate(store);
        if (terminalStoreRepository.update(store) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "门店「" + store.getName() + "」已闭店，新订单将被拦截";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String reopen(PartnerStoreCloseCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("门店 id 不能为空");
        }
        FePartnerTerminalStore store = terminalStoreRepository.selectById(cmd.getId());
        if (store == null || PartnerStoreStatusEnum.ACTIVE.getCode().equals(store.getStatus())) {
            throw new ServiceException("只有闭店或装修中的门店可以恢复营业");
        }
        assertParentScope(store.getPartnerId());
        String was = store.getStatus();
        store.setStatus(PartnerStoreStatusEnum.ACTIVE.getCode());
        store.setCloseReason(null);
        stampUpdate(store);
        if (terminalStoreRepository.update(store) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return PartnerStoreStatusEnum.CLOSED.getCode().equals(was)
                ? "门店「" + store.getName() + "」已重新营业"
                : "门店「" + store.getName() + "」装修完成，恢复营业";
    }

    // ==================== 内部工具 ====================

    private FePartnerSelloutOrder requireOrderInScope(PartnerSelloutActionCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("终端订单 id 不能为空");
        }
        FePartnerSelloutOrder order = selloutOrderRepository.selectById(cmd.getId());
        if (order == null) {
            throw new ServiceException(ORDER_NOT_FOUND);
        }
        assertParentScope(order.getPartnerId());
        return order;
    }

    private FePartnerTerminalStore requireStoreInScope(Long storeId) {
        if (storeId == null) {
            throw new ServiceException("门店 id 不能为空");
        }
        FePartnerTerminalStore store = terminalStoreRepository.selectById(storeId);
        if (store == null) {
            throw new ServiceException("门店不存在");
        }
        assertParentScope(store.getPartnerId());
        return store;
    }

    private void assertParentScope(Long partnerId) {
        FePartner parent = partnerRepository.selectById(partnerId);
        PartnerScopeGuard.assertScope(parent);
    }

    /** orderNo=SO{yyyyMMdd}{(未删除总数+1)%1000 三位} */
    private String nextOrderNo() {
        long seq = (selloutOrderRepository.countAll() + 1) % 1000;
        return "SO" + LocalDate.now().format(DAY_COMPACT) + String.format("%03d", seq);
    }

    /** 退货回写当月 POS returns：无行建 sellIn=0/sellOut=0/returns=金额；有行累加（scale 2 HALF_UP） */
    private void addMonthlyReturns(Long partnerId, BigDecimal amount) {
        String month = LocalDate.now().format(MONTH);
        FePartnerPosMonthly pos = posMonthlyRepository.selectByPartnerIdAndMonth(partnerId, month);
        if (pos == null) {
            pos = new FePartnerPosMonthly();
            pos.setPartnerId(partnerId);
            pos.setMonth(month);
            pos.setSellIn(BigDecimal.ZERO);
            pos.setSellOut(BigDecimal.ZERO);
            pos.setReturns(amount.setScale(2, RoundingMode.HALF_UP));
            pos.setDelFlag(FLAG_OFF);
            pos.setVersion(1);
            stampCreate(pos);
            posMonthlyRepository.insert(pos);
            return;
        }
        BigDecimal returns = pos.getReturns() == null ? BigDecimal.ZERO : pos.getReturns();
        pos.setReturns(returns.add(amount).setScale(2, RoundingMode.HALF_UP));
        stampUpdate(pos);
        if (posMonthlyRepository.update(pos) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    private void stampCreate(FePartnerSelloutOrder e) {
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerSelloutOrder e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerTerminalStore e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerPosMonthly e) {
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPosMonthly e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}
