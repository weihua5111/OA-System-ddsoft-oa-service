package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerPriceProtectionCmd;
import org.flowengine.partner.application.cmd.PartnerProtectionSettleCmd;
import org.flowengine.partner.application.service.FePartnerPriceProtectionService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceProtection;
import org.flowengine.partner.domain.enums.PartnerPayoutTypeEnum;
import org.flowengine.partner.domain.enums.PartnerProtectionStatusEnum;
import org.flowengine.partner.domain.enums.PartnerStockScopeEnum;
import org.flowengine.partner.domain.query.FePartnerPriceProtectionQuery;
import org.flowengine.partner.domain.repository.FePartnerPriceProtectionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 价格保护应用服务实现（契约 04 卷 §4.3 / 附录 A.52，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；create 守卫按契约（比 demo 严格从契约）：
 * 保护期 protectFrom/protectTo 必填、适用库存范围 stockScope 必填、库存数量 > 0、申请原因必填；
 * status=submitted / applyTime=今天 / applicant=登录展示名由后端落；
 * diffAmount 可空（空则按 (原价-新价)*库存数量 scale4）。
 *
 * <p>settle 审批/结算：status ∈ approved/rejected/settled；已结算（settled）重复调用
 * 抛「该价格保护申请已结算，不能重复操作」（契约幂等要求，文案实现定义，§4.9 注明）；
 * 其余状态迁移无前置守卫（demo 同源）；opinion 落附加列。</p>
 */
@Slf4j
@Service("partnerPriceProtectionService")
@RequiredArgsConstructor
public class FePartnerPriceProtectionServiceImpl implements FePartnerPriceProtectionService {

    private final FePartnerPriceProtectionRepository priceProtectionRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "价格保护申请不存在或已删除";
    private static final String SCOPE_LABEL = "价格保护申请";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public PageResult<FePartnerPriceProtection> page(int pageNum, int pageSize, FePartnerPriceProtectionQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerPriceProtectionQuery q = query == null ? new FePartnerPriceProtectionQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return priceProtectionRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerPriceProtection detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerPriceProtectionCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("价格保护申请信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请选择伙伴");
        }
        requireText(cmd.getPeriod(), "期间为必填项");
        requireText(cmd.getSku(), "SKU 为必填项");
        requireText(cmd.getProduct(), "产品名称为必填项");
        // 契约 §4.3 守卫（需求 M5.13：保护期 + 适用库存范围必须显式建模）
        requireText(cmd.getProtectFrom(), "请填写保护期开始日期");
        requireDate(cmd.getProtectFrom(), "保护期开始日期");
        requireText(cmd.getProtectTo(), "请填写保护期结束日期");
        requireDate(cmd.getProtectTo(), "保护期结束日期");
        requireText(cmd.getStockScope(), "请选择适用库存范围");
        requireStockScope(cmd.getStockScope().trim());
        if (cmd.getStockQty() == null || cmd.getStockQty() <= 0) {
            throw new ServiceException("库存数量必须大于 0");
        }
        requireText(cmd.getReason(), "申请原因为必填项");
        String settleType = StringUtils.isBlank(cmd.getSettleType()) ? "deduct" : cmd.getSettleType().trim();
        requireSettleType(settleType);

        BigDecimal origPrice = cmd.getOrigPrice() == null ? BigDecimal.ZERO : cmd.getOrigPrice();
        BigDecimal newPrice = cmd.getNewPrice() == null ? BigDecimal.ZERO : cmd.getNewPrice();
        BigDecimal diffAmount = cmd.getDiffAmount() != null ? cmd.getDiffAmount()
                : origPrice.subtract(newPrice).multiply(BigDecimal.valueOf(cmd.getStockQty()))
                        .setScale(4, RoundingMode.HALF_UP);

        FePartnerPriceProtection entity = new FePartnerPriceProtection();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setSku(cmd.getSku().trim());
        entity.setProduct(cmd.getProduct().trim());
        entity.setOrigPrice(origPrice);
        entity.setNewPrice(newPrice);
        entity.setStockQty(cmd.getStockQty());
        entity.setDiffAmount(diffAmount);
        entity.setProtectFrom(cmd.getProtectFrom().trim());
        entity.setProtectTo(cmd.getProtectTo().trim());
        entity.setStockScope(cmd.getStockScope().trim());
        entity.setReason(cmd.getReason().trim());
        entity.setStatus("submitted");
        entity.setSettleType(settleType);
        entity.setApplicant(PartnerAudit.nickName());
        entity.setApplyTime(LocalDate.now().format(DATE));
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return priceProtectionRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerPriceProtectionCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("价格保护申请 id 不能为空");
        }
        FePartnerPriceProtection entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartnerId() != null) {
            entity.setPartnerId(cmd.getPartnerId());
        }
        if (cmd.getPeriod() != null) {
            requireText(cmd.getPeriod(), "期间为必填项");
            entity.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getSku() != null) {
            requireText(cmd.getSku(), "SKU 为必填项");
            entity.setSku(cmd.getSku().trim());
        }
        if (cmd.getProduct() != null) {
            requireText(cmd.getProduct(), "产品名称为必填项");
            entity.setProduct(cmd.getProduct().trim());
        }
        if (cmd.getOrigPrice() != null) {
            entity.setOrigPrice(cmd.getOrigPrice());
        }
        if (cmd.getNewPrice() != null) {
            entity.setNewPrice(cmd.getNewPrice());
        }
        if (cmd.getStockQty() != null) {
            if (cmd.getStockQty() <= 0) {
                throw new ServiceException("库存数量必须大于 0");
            }
            entity.setStockQty(cmd.getStockQty());
        }
        if (cmd.getDiffAmount() != null) {
            entity.setDiffAmount(cmd.getDiffAmount());
        }
        if (cmd.getProtectFrom() != null) {
            requireText(cmd.getProtectFrom(), "请填写保护期开始日期");
            requireDate(cmd.getProtectFrom(), "保护期开始日期");
            entity.setProtectFrom(cmd.getProtectFrom().trim());
        }
        if (cmd.getProtectTo() != null) {
            requireText(cmd.getProtectTo(), "请填写保护期结束日期");
            requireDate(cmd.getProtectTo(), "保护期结束日期");
            entity.setProtectTo(cmd.getProtectTo().trim());
        }
        if (cmd.getStockScope() != null) {
            requireText(cmd.getStockScope(), "请选择适用库存范围");
            requireStockScope(cmd.getStockScope().trim());
            entity.setStockScope(cmd.getStockScope().trim());
        }
        if (cmd.getReason() != null) {
            requireText(cmd.getReason(), "申请原因为必填项");
            entity.setReason(cmd.getReason().trim());
        }
        if (cmd.getSettleType() != null) {
            requireSettleType(cmd.getSettleType().trim());
            entity.setSettleType(cmd.getSettleType().trim());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (priceProtectionRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的价格保护申请");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        priceProtectionRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void settle(Long id, PartnerProtectionSettleCmd cmd) {
        FePartnerPriceProtection entity = requireExists(id);
        if (cmd == null) {
            throw new ServiceException("审批信息不能为空");
        }
        requireText(cmd.getStatus(), "审批状态为必填项");
        String status = cmd.getStatus().trim();
        if (!"approved".equals(status) && !"rejected".equals(status) && !"settled".equals(status)) {
            throw new ServiceException("审批状态不正确，应为 approved/rejected/settled");
        }
        // 契约 §4.3 幂等：已结算的申请重复调用 → 明确 msg，不重复抵扣
        if ("settled".equals(entity.getStatus())) {
            throw new ServiceException("该价格保护申请已结算，不能重复操作");
        }
        entity.setStatus(status);
        if (cmd.getOpinion() != null) {
            entity.setOpinion(cmd.getOpinion());
        }
        stampUpdate(entity);
        if (priceProtectionRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 私有辅助 ====================

    private FePartnerPriceProtection requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("价格保护申请 id 不能为空");
        }
        FePartnerPriceProtection entity = priceProtectionRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireStockScope(String scope) {
        if (!PartnerStockScopeEnum.isValid(scope)) {
            throw new ServiceException("适用库存范围不正确，应为 batch/sku/channel");
        }
    }

    private void requireSettleType(String type) {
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

    private void fillOwnerFromLogin(FePartnerPriceProtection e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerPriceProtection e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPriceProtection e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}