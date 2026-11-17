package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerPriceBindPolicyCmd;
import org.flowengine.partner.application.cmd.PartnerPriceChangeCmd;
import org.flowengine.partner.application.cmd.PartnerPriceChangeReviewCmd;
import org.flowengine.partner.application.cmd.PartnerPriceItemCmd;
import org.flowengine.partner.application.dto.PartnerPriceConsistencyDTO;
import org.flowengine.partner.application.service.FePartnerPricebookService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PricebookCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceChange;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.domain.entity.FePartnerPriceRebatePolicy;
import org.flowengine.partner.domain.enums.PartnerPolicyStatusEnum;
import org.flowengine.partner.domain.enums.PartnerPriceChangeFieldEnum;
import org.flowengine.partner.domain.enums.PartnerPriceChangeStatusEnum;
import org.flowengine.partner.domain.enums.PartnerPriceStatusEnum;
import org.flowengine.partner.domain.query.FePartnerPriceItemQuery;
import org.flowengine.partner.domain.repository.FePartnerPriceChangeRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceItemRepository;
import org.flowengine.partner.domain.repository.FePartnerPriceRebatePolicyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 价盘应用服务实现（契约 03 卷 §3.4 专项族 pricebook，company 档）。
 * 20261116-chenweihua：只注入 Repository 端口；demo/pricebook.ts 守卫序与文案逐字复刻。
 *
 * <p><b>归属</b>：价盘跨分公司统一（company 档），无归属列、不做 scope 收敛；
 * 不建契约外通用 CRUD——价格修改一律走 change / change/review 审批动作，不直接改价。
 *
 * <p><b>契约扩展</b>：field 四值含 standardPrice（demo 类型只有三值，契约 §3.6 明确列出），
 * 层级投影对 standardPrice 以新值替换标准价后再判倒挂（{@link PricebookCalc#hierarchyErrorAfterChange}）。
 *
 * <p><b>审核口径</b>：与续期审核不同，价盘变更审核无「审批人≠申请人」守卫（demo 真源）；
 * 通过置 approved（非 implemented）并回写价盘对应字段，promoPrice 变更同时回写促销期
 * （c.promoStart ?? p.promoStart），业务 updatedBy=审批人。
 *
 * <p><b>动作 version 口径</b>：加载存量实体→改业务字段→stampUpdate→repository.update，
 * 实体保留加载时 version，由 MyBatis-Plus @Version 自动 bump；update==0 一律乐观锁冲突文案。
 */
@Slf4j
@Service("partnerPricebookService")
@RequiredArgsConstructor
public class FePartnerPricebookServiceImpl implements FePartnerPricebookService {

    private final FePartnerPriceItemRepository priceItemRepository;
    private final FePartnerPriceChangeRepository priceChangeRepository;
    private final FePartnerPriceRebatePolicyRepository rebatePolicyRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "价盘记录不存在";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final String DEFAULT_CATEGORY = "未分类";

    // ==================== 查询 ====================

    @Override
    public PageResult<FePartnerPriceItem> page(int pageNum, int pageSize, FePartnerPriceItemQuery query) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        FePartnerPriceItemQuery effective = query == null ? new FePartnerPriceItemQuery() : query;
        return priceItemRepository.selectPage(num, size, effective);
    }

    @Override
    public List<FePartnerPriceChange> changes(Long priceId) {
        if (priceId == null) {
            throw new ServiceException("价盘 id 不能为空");
        }
        return priceChangeRepository.selectByPriceId(priceId);
    }

    @Override
    public List<PartnerPriceConsistencyDTO> consistency() {
        String today = LocalDate.now().format(DATE);
        List<PartnerPriceConsistencyDTO> rows = new ArrayList<>();
        for (FePartnerPriceItem p : priceItemRepository.selectAll()) {
            List<String> issues = PricebookCalc.consistencyIssuesOf(p, today);
            if (!issues.isEmpty()) {
                rows.add(new PartnerPriceConsistencyDTO(p.getSku(), issues));
            }
        }
        return rows;
    }

    // ==================== 新建 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerPriceItemCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("价盘信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getSku()) || StringUtils.isBlank(cmd.getProduct())) {
            throw new ServiceException("SKU 与产品名称为必填项");
        }
        if (priceItemRepository.countBySku(cmd.getSku().trim()) > 0) {
            throw new ServiceException("SKU " + cmd.getSku() + " 已存在，价盘不允许重复 SKU");
        }
        if (isNotPositive(cmd.getStandardPrice()) || isNotPositive(cmd.getChannelPrice())
                || isNotPositive(cmd.getAuthPrice())) {
            throw new ServiceException("标准价 / 渠道价 / 授权价必须大于 0");
        }
        String err = PricebookCalc.hierarchyError(cmd.getStandardPrice(), cmd.getChannelPrice(), cmd.getAuthPrice());
        if (err != null) {
            throw new ServiceException(err);
        }
        if (StringUtils.isBlank(cmd.getEffectiveFrom()) || StringUtils.isBlank(cmd.getEffectiveTo())
                || cmd.getEffectiveTo().compareTo(cmd.getEffectiveFrom()) <= 0) {
            throw new ServiceException("请填写有效期，且失效日必须晚于生效日");
        }

        String today = LocalDate.now().format(DATE);
        FePartnerPriceItem entity = new FePartnerPriceItem();
        entity.setSku(cmd.getSku().trim());
        entity.setProduct(cmd.getProduct().trim());
        entity.setCategory(StringUtils.isNotBlank(cmd.getCategory()) ? cmd.getCategory().trim() : DEFAULT_CATEGORY);
        entity.setStandardPrice(cmd.getStandardPrice());
        entity.setChannelPrice(cmd.getChannelPrice());
        entity.setAuthPrice(cmd.getAuthPrice());
        entity.setPromoPrice(null);
        entity.setPromoStart(null);
        entity.setPromoEnd(null);
        entity.setEffectiveFrom(cmd.getEffectiveFrom());
        entity.setEffectiveTo(cmd.getEffectiveTo());
        entity.setStatus(PartnerPriceStatusEnum.DRAFT.getCode());
        entity.setPolicyId(cmd.getPolicyId());
        entity.setUpdatedBy(displayName());
        entity.setUpdatedAt(today);
        entity.setDelFlag(FLAG_OFF);
        entity.setVersion(1);
        stampCreate(entity);
        return priceItemRepository.insert(entity);
    }

    // ==================== 变更审批 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String applyChange(PartnerPriceChangeCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("价格变更信息不能为空");
        }
        if (cmd.getPriceId() == null) {
            throw new ServiceException("价盘 id 不能为空");
        }
        FePartnerPriceItem p = priceItemRepository.selectById(cmd.getPriceId());
        if (p == null) {
            throw new ServiceException(NOT_FOUND);
        }
        if (!PartnerPriceChangeFieldEnum.isValid(cmd.getField())) {
            throw new ServiceException("变更字段非法");
        }
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写变更原因，审批需要依据");
        }
        if (isNotPositive(cmd.getNewValue())) {
            throw new ServiceException("新价格必须大于 0");
        }
        String err = PricebookCalc.hierarchyErrorAfterChange(p, cmd.getField(), cmd.getNewValue());
        if (err != null) {
            throw new ServiceException(err + "，变更被拦下");
        }
        if (PartnerPriceChangeFieldEnum.PROMO_PRICE.getCode().equals(cmd.getField())) {
            if (cmd.getNewValue().compareTo(p.getAuthPrice()) < 0) {
                throw new ServiceException("促销价不能低于授权价下限");
            }
            if (cmd.getNewValue().compareTo(p.getChannelPrice()) >= 0) {
                throw new ServiceException("促销价必须低于渠道价，否则没有促销意义");
            }
            if (StringUtils.isBlank(cmd.getPromoStart()) || StringUtils.isBlank(cmd.getPromoEnd())) {
                throw new ServiceException("促销价变更必须同时填写促销起止日期");
            }
            if (cmd.getPromoStart().compareTo(p.getEffectiveFrom()) < 0
                    || cmd.getPromoEnd().compareTo(p.getEffectiveTo()) > 0) {
                throw new ServiceException("促销期必须落在价盘有效期内");
            }
        }
        if (priceChangeRepository.countPendingByPriceIdAndField(p.getId(), cmd.getField()) > 0) {
            throw new ServiceException("该字段已有待审批变更，请先处理完再提新单");
        }

        FePartnerPriceChange change = new FePartnerPriceChange();
        change.setPriceId(p.getId());
        change.setField(cmd.getField());
        change.setOldValue(valueOfField(p, cmd.getField()));
        change.setNewValue(cmd.getNewValue());
        change.setPromoStart(blankToNull(cmd.getPromoStart()));
        change.setPromoEnd(blankToNull(cmd.getPromoEnd()));
        change.setOldPromoStart(p.getPromoStart());
        change.setOldPromoEnd(p.getPromoEnd());
        change.setReason(cmd.getReason().trim());
        change.setApplicant(displayName());
        change.setAppliedAt(LocalDate.now().format(DATE));
        change.setStatus(PartnerPriceChangeStatusEnum.PENDING.getCode());
        change.setDelFlag(FLAG_OFF);
        change.setVersion(1);
        stampCreate(change);
        priceChangeRepository.insert(change);
        return "变更已提交，审批通过后才会回写价盘";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String reviewChange(PartnerPriceChangeReviewCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("价格变更审核信息不能为空");
        }
        if (cmd.getChangeId() == null) {
            throw new ServiceException("变更申请 id 不能为空");
        }
        FePartnerPriceChange change = priceChangeRepository.selectById(cmd.getChangeId());
        if (change == null || !PartnerPriceChangeStatusEnum.PENDING.getCode().equals(change.getStatus())) {
            throw new ServiceException("只有待审批的变更可以处理");
        }
        if (StringUtils.isBlank(cmd.getOpinion())) {
            throw new ServiceException("请填写审批意见，留痕不能为空");
        }
        String approver = StringUtils.isNotBlank(cmd.getApprover()) ? cmd.getApprover().trim() : displayName();
        boolean approved = Boolean.TRUE.equals(cmd.getApproved());
        String today = LocalDate.now().format(DATE);

        change.setStatus(approved ? PartnerPriceChangeStatusEnum.APPROVED.getCode()
                : PartnerPriceChangeStatusEnum.REJECTED.getCode());
        change.setApprover(approver);
        change.setApprovedAt(today);
        change.setOpinion(cmd.getOpinion().trim());
        stampUpdate(change);
        if (priceChangeRepository.update(change) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        if (approved) {
            FePartnerPriceItem p = priceItemRepository.selectById(change.getPriceId());
            if (p != null) {
                writeField(p, change.getField(), change.getNewValue());
                if (PartnerPriceChangeFieldEnum.PROMO_PRICE.getCode().equals(change.getField())) {
                    p.setPromoStart(change.getPromoStart() != null ? change.getPromoStart() : p.getPromoStart());
                    p.setPromoEnd(change.getPromoEnd() != null ? change.getPromoEnd() : p.getPromoEnd());
                }
                p.setUpdatedBy(approver);
                p.setUpdatedAt(today);
                stampUpdate(p);
                if (priceItemRepository.update(p) == 0) {
                    throw new ServiceException(CONFLICT_MSG);
                }
            }
            return "变更已通过并回写价盘";
        }
        return "变更已驳回，价盘保持原状";
    }

    // ==================== 政策绑定 / 启用 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String bindPolicy(Long priceId, PartnerPriceBindPolicyCmd cmd) {
        if (priceId == null) {
            throw new ServiceException("价盘 id 不能为空");
        }
        if (cmd == null || cmd.getPolicyId() == null) {
            throw new ServiceException("政策 id 不能为空");
        }
        FePartnerPriceItem p = priceItemRepository.selectById(priceId);
        FePartnerPriceRebatePolicy policy = rebatePolicyRepository.selectById(cmd.getPolicyId());
        if (p == null || policy == null) {
            throw new ServiceException("价盘或政策不存在");
        }
        if (!PartnerPolicyStatusEnum.ACTIVE.getCode().equals(policy.getStatus())) {
            throw new ServiceException("只能绑定生效中的政策");
        }
        p.setPolicyId(policy.getId());
        p.setUpdatedAt(LocalDate.now().format(DATE));
        stampUpdate(p);
        if (priceItemRepository.update(p) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return p.getSku() + " 已绑定「" + policy.getName() + "」";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String activate(Long priceId) {
        if (priceId == null) {
            throw new ServiceException("价盘 id 不能为空");
        }
        FePartnerPriceItem p = priceItemRepository.selectById(priceId);
        if (p == null || !PartnerPriceStatusEnum.DRAFT.getCode().equals(p.getStatus())) {
            throw new ServiceException("只有草稿可以启用");
        }
        if (p.getPolicyId() == null) {
            throw new ServiceException("启用前必须绑定返利政策，否则结算无法计提");
        }
        if (p.getEffectiveTo().compareTo(LocalDate.now().format(DATE)) < 0) {
            throw new ServiceException("有效期已过，不能启用");
        }
        p.setStatus(PartnerPriceStatusEnum.ACTIVE.getCode());
        p.setUpdatedAt(LocalDate.now().format(DATE));
        stampUpdate(p);
        if (priceItemRepository.update(p) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        return p.getSku() + " 已启用";
    }

    // ==================== 内部工具 ====================

    private boolean isNotPositive(BigDecimal value) {
        return value == null || value.compareTo(BigDecimal.ZERO) <= 0;
    }

    private String blankToNull(String value) {
        return StringUtils.isBlank(value) ? null : value;
    }

    /** 变更前快照：demo oldValue = p[field] ?? 0（promoPrice 为 null 时记 0） */
    private BigDecimal valueOfField(FePartnerPriceItem p, String field) {
        BigDecimal value = switch (field) {
            case "standardPrice" -> p.getStandardPrice();
            case "channelPrice" -> p.getChannelPrice();
            case "authPrice" -> p.getAuthPrice();
            case "promoPrice" -> p.getPromoPrice();
            default -> null;
        };
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 审批通过回写价盘对应档位（standardPrice 为契约扩展字段） */
    private void writeField(FePartnerPriceItem p, String field, BigDecimal newValue) {
        switch (field) {
            case "standardPrice" -> p.setStandardPrice(newValue);
            case "channelPrice" -> p.setChannelPrice(newValue);
            case "authPrice" -> p.setAuthPrice(newValue);
            case "promoPrice" -> p.setPromoPrice(newValue);
            default -> throw new ServiceException("变更字段非法");
        }
    }

    /** 展示名：昵称优先，无登录态兜底登录账号（审计列口径） */
    private String displayName() {
        String nick = PartnerAudit.nickName();
        return StringUtils.isNotBlank(nick) ? nick : PartnerAudit.username();
    }

    private void stampCreate(FePartnerPriceItem e) {
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPriceItem e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerPriceChange e) {
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPriceChange e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}