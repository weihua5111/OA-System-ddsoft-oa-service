package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.partner.application.cmd.PartnerPortalAfterSalesCmd;
import org.flowengine.partner.application.cmd.PartnerPortalAfterSalesHandleCmd;
import org.flowengine.partner.application.service.FePartnerPortalAfterSalesService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerPortalAfterSales;
import org.flowengine.partner.domain.entity.FePartnerPortalOrder;
import org.flowengine.partner.domain.enums.PartnerPortalAfterSalesStatusEnum;
import org.flowengine.partner.domain.enums.PartnerPortalAfterSalesTypeEnum;
import org.flowengine.partner.domain.enums.PartnerPortalOrderStatusEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.flowengine.partner.domain.repository.FePartnerPortalAfterSalesRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 门户售后应用服务（退货 / 换货 / 索赔）。
 * 只注入 Repository 端口（售后端口 + 订单端口 + 主档端口）。
 *
 * <p>申请守卫序逐字搬 oa-web demo/portal-aftersales.ts 的 checkAfterSales：
 * 门户准入（合格伙伴）→ 订单存在 → 订单属本伙伴 → 已发货/已收货 → 无未完结售后单 →
 * 类型合法 → 原因必填 → 数量/金额。金额口径是「元」：退货/换货 = qty × 订单单价，
 * 索赔取申报金额且数量固定取订单数量（前端演示层按万元展示时自行 / 10000）。
 *
 * <p>cancel 仅待处理可撤销；handle 由平台侧落（受理 / 驳回 / 完结），回复必填。
 * 动作冲突 update==0 → 乐观锁文案。
 */
@Slf4j
@Service("partnerPortalAfterSalesService")
@RequiredArgsConstructor
public class FePartnerPortalAfterSalesServiceImpl implements FePartnerPortalAfterSalesService {

    private final FePartnerPortalAfterSalesRepository afterSalesRepository;
    private final FePartnerPortalOrderRepository orderRepository;
    private final FePartnerRepository partnerRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int AMOUNT_SCALE = 2;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "售后单不存在";
    private static final String ID_REQUIRED = "售后单 id 不能为空";
    private static final String PORTAL_GATE_MSG = "只有「合格」状态的伙伴可以使用自助门户";

    @Override
    public PageResult<FePartnerPortalAfterSales> page(int pageNum, int pageSize, Long partnerId) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        return afterSalesRepository.selectPage(num, size, partnerId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerPortalAfterSalesCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("售后信息不能为空");
        }
        FePartner partner = cmd.getPartnerId() == null ? null : partnerRepository.selectById(cmd.getPartnerId());
        if (partner == null) {
            throw new ServiceException("请选择伙伴");
        }
        if (!PartnerStatusEnum.QUALIFIED.getCode().equals(partner.getStatus())) {
            throw new ServiceException(PORTAL_GATE_MSG);
        }
        FePartnerPortalOrder order = cmd.getOrderId() == null ? null : orderRepository.selectById(cmd.getOrderId());
        if (order == null) {
            throw new ServiceException("请选择可申请售后的订单");
        }
        if (!cmd.getPartnerId().equals(order.getPartnerId())) {
            throw new ServiceException("不能对其他伙伴的订单申请售后");
        }
        if (!PartnerPortalOrderStatusEnum.SHIPPED.getCode().equals(order.getStatus())
                && !PartnerPortalOrderStatusEnum.RECEIVED.getCode().equals(order.getStatus())) {
            throw new ServiceException("只有已发货或已收货的订单可以申请售后");
        }
        if (afterSalesRepository.existsOpenByOrderId(order.getId())) {
            throw new ServiceException("该订单已有未完结的售后单，请等处理结果");
        }
        PartnerPortalAfterSalesTypeEnum type = PartnerPortalAfterSalesTypeEnum.of(cmd.getType());
        if (type == null) {
            throw new ServiceException("请选择售后类型");
        }
        String reason = trimToNull(cmd.getReason());
        if (reason == null) {
            throw new ServiceException("请填写售后原因");
        }
        int qty;
        BigDecimal amount;
        if (type == PartnerPortalAfterSalesTypeEnum.CLAIM) {
            if (cmd.getClaimAmount() == null || cmd.getClaimAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("索赔金额必须大于 0");
            }
            // 索赔按整单申报，数量固定取订单数量，避免前端另报一个与订单对不上的数
            qty = order.getQty() == null ? 0 : order.getQty();
            amount = cmd.getClaimAmount().setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        } else {
            if (cmd.getQty() == null || cmd.getQty() <= 0) {
                throw new ServiceException("数量必须大于 0");
            }
            if (order.getQty() != null && cmd.getQty() > order.getQty()) {
                throw new ServiceException("数量不能超过订单数量 " + order.getQty());
            }
            qty = cmd.getQty();
            BigDecimal price = order.getPrice() == null ? BigDecimal.ZERO : order.getPrice();
            amount = price.multiply(BigDecimal.valueOf(qty)).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        }
        LocalDate now = PortalTradeCalc.today();
        FePartnerPortalAfterSales entity = new FePartnerPortalAfterSales()
                .setAsNo("AS-" + now.getYear() + "-" + SnowflakeIdUtils.nextIdStr())
                .setPartnerId(order.getPartnerId())
                .setOrderId(order.getId())
                .setOrderNo(order.getOrderNo())
                .setSku(order.getSku())
                .setProduct(order.getProduct())
                .setType(type.getCode())
                .setQty(qty)
                .setAmount(amount)
                .setReason(reason)
                .setStatus(PartnerPortalAfterSalesStatusEnum.SUBMITTED.getCode())
                .setCreatedAt(PortalTradeCalc.formatDate(now))
                .setVersion(1);
        stampCreate(entity);
        return afterSalesRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String cancel(Long id) {
        FePartnerPortalAfterSales c = requireCase(id);
        if (!PartnerPortalAfterSalesStatusEnum.SUBMITTED.getCode().equals(c.getStatus())) {
            throw new ServiceException("只有待处理的售后单可以撤销");
        }
        c.setStatus(PartnerPortalAfterSalesStatusEnum.CANCELLED.getCode());
        c.setHandledAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        stampUpdate(c);
        if (afterSalesRepository.update(c) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "售后单 " + c.getAsNo() + " 已撤销";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String handle(Long id, PartnerPortalAfterSalesHandleCmd cmd) {
        FePartnerPortalAfterSales c = requireCase(id);
        if (cmd == null) {
            throw new ServiceException("处理信息不能为空");
        }
        PartnerPortalAfterSalesStatusEnum target = PartnerPortalAfterSalesStatusEnum.of(cmd.getStatus());
        if (target == null || target == PartnerPortalAfterSalesStatusEnum.SUBMITTED
                || target == PartnerPortalAfterSalesStatusEnum.CANCELLED) {
            throw new ServiceException("请选择处理结果");
        }
        String reply = trimToNull(cmd.getReply());
        if (reply == null) {
            throw new ServiceException("请填写处理回复");
        }
        if (!PartnerPortalAfterSalesStatusEnum.isOpen(c.getStatus())) {
            throw new ServiceException("只有待处理或已受理的售后单可以处理");
        }
        c.setStatus(target.getCode());
        c.setReply(reply);
        c.setHandledAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        stampUpdate(c);
        if (afterSalesRepository.update(c) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return "售后单 " + c.getAsNo() + " " + target.getLabel();
    }

    // ==================== 内部工具 ====================

    private FePartnerPortalAfterSales requireCase(Long id) {
        if (id == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerPortalAfterSales c = afterSalesRepository.selectById(id);
        if (c == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return c;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void stampCreate(FePartnerPortalAfterSales c) {
        c.setDelFlag(FLAG_OFF);
        c.setCreateBy(PartnerAudit.username());
        c.setCreateTime(LocalDateTime.now());
        c.setUpdateBy(PartnerAudit.username());
        c.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPortalAfterSales c) {
        c.setUpdateBy(PartnerAudit.username());
        c.setUpdateTime(LocalDateTime.now());
    }
}
