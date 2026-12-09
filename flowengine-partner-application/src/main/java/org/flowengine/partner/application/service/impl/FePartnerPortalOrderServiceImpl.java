package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.partner.application.cmd.PartnerPortalOrderCmd;
import org.flowengine.partner.application.service.FePartnerPortalOrderService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerPortalOrder;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.domain.enums.PartnerPortalOrderStatusEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.flowengine.partner.domain.repository.FePartnerPortalOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceItemRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 伙伴订单应用服务（契约 05 卷 §5.6 专项族 portal）。
 * 只注入 Repository 端口（订单端口 + 价盘端口 + 主档端口）。
 *
 * <p>创建守卫序逐字搬 demo createOrder：门户准入（合格伙伴，§5.13 门户闸一致适用）→
 * 目录内生效中产品（「请选择目录内生效中的产品」）→ 数量 &gt; 0（「下单数量必须大于 0」）；
 * 缺省 draft/createdAt=今日，成交单价取门户提货价 portalPriceOf（促销期内促销价否则渠道价）。
 *
 * <p>submit/cancel/confirm-receive 逐字搬 demo：仅草稿可提交（数量与单价 &gt; 0）；
 * 已收货/已取消不可取消、已发货走退货流程、取消原因必填；仅已发货可确认收货。
 * confirmed/shipped 由平台侧的 confirm/ship 落（不在门户自助动作里）。
 * 动作冲突 update==0 → 乐观锁文案。
 */
@Slf4j
@Service("partnerPortalOrderService")
@RequiredArgsConstructor
public class FePartnerPortalOrderServiceImpl implements FePartnerPortalOrderService {

    private final FePartnerPortalOrderRepository orderRepository;
    private final FePartnerPriceItemRepository priceItemRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String PRICE_ACTIVE = "active";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "订单不存在";
    private static final String ID_REQUIRED = "订单 id 不能为空";
    private static final String PORTAL_GATE_MSG = "只有「合格」状态的伙伴可以使用自助门户";

    @Override
    public PageResult<FePartnerPortalOrder> page(int pageNum, int pageSize, Long partnerId) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        return orderRepository.selectPage(num, size, partnerId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerPortalOrderCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("订单信息不能为空");
        }
        FePartner partner = cmd.getPartnerId() == null ? null : partnerRepository.selectById(cmd.getPartnerId());
        if (partner == null) {
            throw new ServiceException("请选择伙伴");
        }
        if (!PartnerStatusEnum.QUALIFIED.getCode().equals(partner.getStatus())) {
            throw new ServiceException(PORTAL_GATE_MSG);
        }
        FePartnerPriceItem item = priceItemRepository.selectBySku(cmd.getSku());
        if (item == null || !PRICE_ACTIVE.equals(item.getStatus())) {
            throw new ServiceException("请选择目录内生效中的产品");
        }
        if (cmd.getQty() == null || cmd.getQty() <= 0) {
            throw new ServiceException("下单数量必须大于 0");
        }
        LocalDate now = PortalTradeCalc.today();
        FePartnerPortalOrder entity = new FePartnerPortalOrder()
                .setOrderNo("PO-" + now.getYear() + "-" + SnowflakeIdUtils.nextIdStr())
                .setPartnerId(cmd.getPartnerId())
                .setSku(item.getSku())
                .setProduct(item.getProduct())
                .setQty(cmd.getQty())
                .setPrice(PortalTradeCalc.portalPriceOf(item, now))
                .setStatus(PartnerPortalOrderStatusEnum.DRAFT.getCode())
                .setCreatedAt(PortalTradeCalc.formatDate(now))
                .setNote(trimToNull(cmd.getNote()))
                .setVersion(1);
        stampCreate(entity);
        return orderRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String submit(Long id) {
        FePartnerPortalOrder o = requireOrder(id);
        if (!PartnerPortalOrderStatusEnum.DRAFT.getCode().equals(o.getStatus())) {
            throw new ServiceException("只有草稿订单可以提交");
        }
        if (o.getQty() == null || o.getQty() <= 0
                || o.getPrice() == null || o.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("订单数量与单价必须大于 0");
        }
        LocalDate now = PortalTradeCalc.today();
        o.setStatus(PartnerPortalOrderStatusEnum.SUBMITTED.getCode());
        o.setSubmittedAt(PortalTradeCalc.formatDate(now));
        stampUpdate(o);
        if (orderRepository.update(o) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "订单 " + o.getOrderNo() + " 已提交，等待平台确认";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String cancel(Long id, String reason) {
        FePartnerPortalOrder o = requireOrder(id);
        if (PartnerPortalOrderStatusEnum.RECEIVED.getCode().equals(o.getStatus())
                || PartnerPortalOrderStatusEnum.CANCELLED.getCode().equals(o.getStatus())) {
            throw new ServiceException("已收货或已取消的订单不能取消");
        }
        if (PartnerPortalOrderStatusEnum.SHIPPED.getCode().equals(o.getStatus())) {
            throw new ServiceException("已发货订单请走退货流程，不能直接取消");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new ServiceException("请填写取消原因，撤单要可追溯");
        }
        LocalDate now = PortalTradeCalc.today();
        o.setStatus(PartnerPortalOrderStatusEnum.CANCELLED.getCode());
        o.setCancelledAt(PortalTradeCalc.formatDate(now));
        o.setCancelReason(reason.trim());
        stampUpdate(o);
        if (orderRepository.update(o) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "订单 " + o.getOrderNo() + " 已取消";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String confirmReceive(Long id) {
        FePartnerPortalOrder o = requireOrder(id);
        if (!PartnerPortalOrderStatusEnum.SHIPPED.getCode().equals(o.getStatus())) {
            throw new ServiceException("只有已发货的订单可以确认收货");
        }
        LocalDate now = PortalTradeCalc.today();
        o.setStatus(PartnerPortalOrderStatusEnum.RECEIVED.getCode());
        o.setReceivedAt(PortalTradeCalc.formatDate(now));
        stampUpdate(o);
        if (orderRepository.update(o) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "订单 " + o.getOrderNo() + " 已确认收货";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String confirm(Long id) {
        FePartnerPortalOrder o = requireOrder(id);
        if (!PartnerPortalOrderStatusEnum.SUBMITTED.getCode().equals(o.getStatus())) {
            throw new ServiceException("只有待确认的订单可以确认");
        }
        LocalDate now = PortalTradeCalc.today();
        o.setStatus(PartnerPortalOrderStatusEnum.CONFIRMED.getCode());
        o.setConfirmedAt(PortalTradeCalc.formatDate(now));
        stampUpdate(o);
        if (orderRepository.update(o) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "订单 " + o.getOrderNo() + " 已确认，等待发货";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String ship(Long id, String trackingNo) {
        FePartnerPortalOrder o = requireOrder(id);
        if (!PartnerPortalOrderStatusEnum.CONFIRMED.getCode().equals(o.getStatus())) {
            throw new ServiceException("只有已确认的订单可以发货");
        }
        String no = trimToNull(trackingNo);
        if (no == null) {
            throw new ServiceException("请填写物流单号");
        }
        LocalDate now = PortalTradeCalc.today();
        o.setStatus(PartnerPortalOrderStatusEnum.SHIPPED.getCode());
        o.setShippedAt(PortalTradeCalc.formatDate(now));
        o.setTrackingNo(no);
        stampUpdate(o);
        if (orderRepository.update(o) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "订单 " + o.getOrderNo() + " 已发货";
    }

    // ==================== 内部工具 ====================

    private FePartnerPortalOrder requireOrder(Long id) {
        if (id == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerPortalOrder o = orderRepository.selectById(id);
        if (o == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return o;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void stampCreate(FePartnerPortalOrder o) {
        o.setDelFlag(FLAG_OFF);
        o.setCreateBy(PartnerAudit.username());
        o.setCreateTime(LocalDateTime.now());
        o.setUpdateBy(PartnerAudit.username());
        o.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPortalOrder o) {
        o.setUpdateBy(PartnerAudit.username());
        o.setUpdateTime(LocalDateTime.now());
    }
}