package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.partner.application.cmd.PartnerPortalInquiryCmd;
import org.flowengine.partner.application.service.FePartnerPortalInquiryService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerPortalInquiry;
import org.flowengine.partner.domain.entity.FePartnerPortalOrder;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.domain.enums.PartnerInquiryStatusEnum;
import org.flowengine.partner.domain.enums.PartnerPortalOrderStatusEnum;
import org.flowengine.partner.domain.enums.PartnerStatusEnum;
import org.flowengine.partner.domain.repository.FePartnerPortalInquiryRepository;
import org.flowengine.partner.domain.repository.FePartnerPortalOrderRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceItemRepository;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 门户询价应用服务（契约 05 卷 §5.6 专项族 portal）。
 * 20261116-chenweihua：只注入 Repository 端口（询价端口 + 价盘端口 + 主档端口 + 订单端口）。
 *
 * <p>创建守卫序逐字搬 demo createInquiry/checkInquiry：门户准入（合格伙伴，契约明列）→
 * 校验外壳「询价被拦截：{逐条原因}」（目录内生效中产品 → 数量 &gt; 0 → 目标价 &gt; 0，分号拼接）；
 * 缺省 submitted/createdAt=今日，inqNo=INQ-{年}-{雪花 id}。
 *
 * <p>接受报价逐字搬 demo acceptQuote：仅已报价可接受（「只有已报价的询价可以接受」）、
 * 报价过期不可接受（「报价已过有效期，请重新询价」）；按报价跨资源生成待确认订单
 * （price=quotedPrice??0、inquiryId 回填、status=submitted），询价闭环置 closed。
 * 先闭环询价（乐观锁冲突即拦截，避免孤儿订单）再 insert 订单，同事务原子。
 */
@Slf4j
@Service("partnerPortalInquiryService")
@RequiredArgsConstructor
public class FePartnerPortalInquiryServiceImpl implements FePartnerPortalInquiryService {

    private final FePartnerPortalInquiryRepository inquiryRepository;
    private final FePartnerPriceItemRepository priceItemRepository;
    private final FePartnerRepository partnerRepository;
    private final FePartnerPortalOrderRepository orderRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String PRICE_ACTIVE = "active";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "询价不存在";
    private static final String ID_REQUIRED = "询价 id 不能为空";
    private static final String PORTAL_GATE_MSG = "只有「合格」状态的伙伴可以使用自助门户";

    @Override
    public PageResult<FePartnerPortalInquiry> page(int pageNum, int pageSize, Long partnerId) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        return inquiryRepository.selectPage(num, size, partnerId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerPortalInquiryCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("询价信息不能为空");
        }
        FePartner partner = cmd.getPartnerId() == null ? null : partnerRepository.selectById(cmd.getPartnerId());
        if (partner == null) {
            throw new ServiceException("请选择伙伴");
        }
        if (!PartnerStatusEnum.QUALIFIED.getCode().equals(partner.getStatus())) {
            throw new ServiceException(PORTAL_GATE_MSG);
        }
        FePartnerPriceItem item = priceItemRepository.selectBySku(cmd.getSku());
        boolean catalogActive = item != null && PRICE_ACTIVE.equals(item.getStatus());
        List<String> issues = new ArrayList<>();
        if (!catalogActive) {
            issues.add("请选择目录内生效中的产品");
        }
        if (cmd.getQty() == null || cmd.getQty() <= 0) {
            issues.add("询价数量必须大于 0");
        }
        if (cmd.getTargetPrice() == null || cmd.getTargetPrice().compareTo(BigDecimal.ZERO) <= 0) {
            issues.add("目标价必须大于 0");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("询价被拦截：" + String.join("；", issues));
        }
        LocalDate now = PortalTradeCalc.today();
        FePartnerPortalInquiry entity = new FePartnerPortalInquiry()
                .setInqNo("INQ-" + now.getYear() + "-" + SnowflakeIdUtils.nextIdStr())
                .setPartnerId(cmd.getPartnerId())
                .setSku(item.getSku())
                .setProduct(item.getProduct())
                .setQty(cmd.getQty())
                .setTargetPrice(cmd.getTargetPrice())
                .setNote(trimToNull(cmd.getNote()))
                .setStatus(PartnerInquiryStatusEnum.SUBMITTED.getCode())
                .setCreatedAt(PortalTradeCalc.formatDate(now))
                .setVersion(1);
        stampCreate(entity);
        return inquiryRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String accept(Long id) {
        if (id == null) {
            throw new ServiceException(ID_REQUIRED);
        }
        FePartnerPortalInquiry x = inquiryRepository.selectById(id);
        if (x == null) {
            throw new ServiceException(NOT_FOUND);
        }
        if (!PartnerInquiryStatusEnum.QUOTED.getCode().equals(x.getStatus())) {
            throw new ServiceException("只有已报价的询价可以接受");
        }
        LocalDate now = PortalTradeCalc.today();
        if (PortalTradeCalc.isQuoteExpired(x.getStatus(), x.getQuoteValidTo(), now)) {
            throw new ServiceException("报价已过有效期，请重新询价");
        }
        FePartnerPortalOrder order = new FePartnerPortalOrder()
                .setOrderNo("PO-" + now.getYear() + "-" + SnowflakeIdUtils.nextIdStr())
                .setPartnerId(x.getPartnerId())
                .setSku(x.getSku())
                .setProduct(x.getProduct())
                .setQty(x.getQty())
                .setPrice(x.getQuotedPrice() == null ? BigDecimal.ZERO : x.getQuotedPrice())
                .setStatus(PartnerPortalOrderStatusEnum.SUBMITTED.getCode())
                .setCreatedAt(PortalTradeCalc.formatDate(now))
                .setSubmittedAt(PortalTradeCalc.formatDate(now))
                .setInquiryId(x.getId())
                .setVersion(1);
        x.setStatus(PartnerInquiryStatusEnum.CLOSED.getCode());
        stampUpdate(x);
        if (inquiryRepository.update(x) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        stampCreate(order);
        orderRepository.insert(order);
        return "已接受报价并生成订单 " + order.getOrderNo() + "（待确认）";
    }

    // ==================== 内部工具 ====================

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void stampCreate(FePartnerPortalInquiry x) {
        x.setDelFlag(FLAG_OFF);
        x.setCreateBy(PartnerAudit.username());
        x.setCreateTime(LocalDateTime.now());
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerPortalOrder x) {
        x.setDelFlag(FLAG_OFF);
        x.setCreateBy(PartnerAudit.username());
        x.setCreateTime(LocalDateTime.now());
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPortalInquiry x) {
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }
}