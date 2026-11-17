package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerDealAcceptCmd;
import org.flowengine.partner.application.cmd.PartnerDealAttributionCmd;
import org.flowengine.partner.application.cmd.PartnerOffPortalDealCmd;
import org.flowengine.partner.application.service.FePartnerOffPortalDealService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerOffPortalDeal;
import org.flowengine.partner.domain.enums.PartnerDealAttributionEnum;
import org.flowengine.partner.domain.enums.PartnerDealSourceEnum;
import org.flowengine.partner.domain.query.FePartnerOffPortalDealQuery;
import org.flowengine.partner.domain.repository.FePartnerOffPortalDealRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 门户外报备应用服务实现（契约 04 卷 §4.5 / 附录 A.56，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；归因守卫下沉到服务层（绕过页面直接调用同样拦得住）：
 * 同一机会归因合计 ≤100%（按不可变机会号分桶，排除自身、排除已驳回——已驳回释放额度）；
 * 同伙伴 + 客户在保护期内已有生效（accepted）报备不能重复受理。
 *
 * <p>create 缺省 status=submitted / attributionType=sourced / attributionPercent=0；
 * 通用 update 不收 status（走 accept 动作）；attribution 动作文案无「不能受理」后缀（demo 同源）。</p>
 */
@Slf4j
@Service("partnerOffPortalDealService")
@RequiredArgsConstructor
public class FePartnerOffPortalDealServiceImpl implements FePartnerOffPortalDealService {

    private final FePartnerOffPortalDealRepository offPortalDealRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "门户外报备不存在或已删除";
    private static final String SCOPE_LABEL = "门户外报备";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    @Override
    public PageResult<FePartnerOffPortalDeal> page(int pageNum, int pageSize, FePartnerOffPortalDealQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerOffPortalDealQuery q = query == null ? new FePartnerOffPortalDealQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return offPortalDealRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerOffPortalDeal detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerOffPortalDealCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("门户外报备信息不能为空");
        }
        requireText(cmd.getPartnerName(), "伙伴名称为必填项");
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请选择伙伴");
        }
        requireText(cmd.getCustomer(), "客户名称为必填项");
        requireText(cmd.getOpportunityId(), "机会号为必填项");
        requireText(cmd.getSource(), "来源为必填项");
        requireSource(cmd.getSource().trim());
        requireText(cmd.getSubmittedAt(), "报备日期为必填项");
        requireDate(cmd.getSubmittedAt(), "报备日期");
        String attributionType = StringUtils.isBlank(cmd.getAttributionType()) ? "sourced" : cmd.getAttributionType().trim();
        requireAttributionType(attributionType);
        BigDecimal percent = cmd.getAttributionPercent() == null ? BigDecimal.ZERO : cmd.getAttributionPercent();
        requirePercentRange(percent);

        FePartnerOffPortalDeal entity = new FePartnerOffPortalDeal();
        entity.setPartnerName(cmd.getPartnerName().trim());
        entity.setPartnerId(cmd.getPartnerId());
        entity.setCustomer(cmd.getCustomer().trim());
        entity.setOpportunityId(cmd.getOpportunityId().trim());
        entity.setContact(cmd.getContact() == null ? "" : cmd.getContact().trim());
        entity.setAmount(cmd.getAmount() == null ? BigDecimal.ZERO : cmd.getAmount());
        entity.setSource(cmd.getSource().trim());
        entity.setSubmittedAt(cmd.getSubmittedAt().trim());
        entity.setStatus("submitted");
        entity.setAttributionType(attributionType);
        entity.setAttributionPercent(percent);
        entity.setToken(cmd.getToken() == null ? "" : cmd.getToken());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return offPortalDealRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerOffPortalDealCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("门户外报备 id 不能为空");
        }
        FePartnerOffPortalDeal entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartnerName() != null) {
            requireText(cmd.getPartnerName(), "伙伴名称为必填项");
            entity.setPartnerName(cmd.getPartnerName().trim());
        }
        if (cmd.getPartnerId() != null) {
            entity.setPartnerId(cmd.getPartnerId());
        }
        if (cmd.getCustomer() != null) {
            requireText(cmd.getCustomer(), "客户名称为必填项");
            entity.setCustomer(cmd.getCustomer().trim());
        }
        if (cmd.getOpportunityId() != null) {
            requireText(cmd.getOpportunityId(), "机会号为必填项");
            entity.setOpportunityId(cmd.getOpportunityId().trim());
        }
        if (cmd.getContact() != null) {
            entity.setContact(cmd.getContact().trim());
        }
        if (cmd.getAmount() != null) {
            entity.setAmount(cmd.getAmount());
        }
        if (cmd.getSource() != null) {
            requireText(cmd.getSource(), "来源为必填项");
            requireSource(cmd.getSource().trim());
            entity.setSource(cmd.getSource().trim());
        }
        if (cmd.getSubmittedAt() != null) {
            requireText(cmd.getSubmittedAt(), "报备日期为必填项");
            requireDate(cmd.getSubmittedAt(), "报备日期");
            entity.setSubmittedAt(cmd.getSubmittedAt().trim());
        }
        if (cmd.getToken() != null) {
            entity.setToken(cmd.getToken());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (offPortalDealRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的门户外报备");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        offPortalDealRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void accept(PartnerDealAcceptCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("门户外报备 id 不能为空");
        }
        if (cmd.getAccepted() == null) {
            throw new ServiceException("受理参数不能为空");
        }
        FePartnerOffPortalDeal entity = requireExists(cmd.getId());
        if (cmd.getAccepted()) {
            BigDecimal others = attributionTotal(entity.getOpportunityId(), entity.getId());
            BigDecimal next = others.add(nz(entity.getAttributionPercent()));
            if (next.compareTo(HUNDRED) > 0) {
                throw new ServiceException("机会 " + entity.getOpportunityId() + " 归因合计将达 "
                        + plainPercent(next) + "%，超过 100%，不能受理");
            }
            List<FePartnerOffPortalDeal> active = offPortalDealRepository
                    .selectAcceptedByPartnerAndCustomer(entity.getPartnerId(), entity.getCustomer());
            boolean dup = active.stream().anyMatch(d -> !d.getId().equals(entity.getId()));
            if (dup) {
                throw new ServiceException("客户「" + entity.getCustomer() + "」在保护期内已有生效报备，不能重复受理");
            }
            entity.setStatus("accepted");
        } else {
            entity.setStatus("rejected");
        }
        stampUpdate(entity);
        if (offPortalDealRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void attribution(Long id, PartnerDealAttributionCmd cmd) {
        FePartnerOffPortalDeal entity = requireExists(id);
        if (cmd == null) {
            throw new ServiceException("归因调整信息不能为空");
        }
        BigDecimal nextPercent = cmd.getAttributionPercent() != null
                ? cmd.getAttributionPercent() : nz(entity.getAttributionPercent());
        requirePercentRange(nextPercent);
        BigDecimal others = attributionTotal(entity.getOpportunityId(), entity.getId());
        BigDecimal next = others.add(nextPercent);
        if (next.compareTo(HUNDRED) > 0) {
            throw new ServiceException("机会 " + entity.getOpportunityId() + " 归因合计将达 "
                    + plainPercent(next) + "%，超过 100%");
        }
        if (cmd.getAttributionType() != null) {
            requireAttributionType(cmd.getAttributionType().trim());
            entity.setAttributionType(cmd.getAttributionType().trim());
        }
        if (cmd.getAttributionPercent() != null) {
            entity.setAttributionPercent(cmd.getAttributionPercent());
        }
        stampUpdate(entity);
        if (offPortalDealRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 私有辅助 ====================

    /** 某机会的归因合计（排除自身、排除已驳回——已驳回释放额度，不占归因上限） */
    private BigDecimal attributionTotal(String opportunityId, Long excludeId) {
        BigDecimal sum = BigDecimal.ZERO;
        for (FePartnerOffPortalDeal d : offPortalDealRepository.selectByOpportunityId(opportunityId)) {
            if (d.getId().equals(excludeId) || "rejected".equals(d.getStatus())) {
                continue;
            }
            sum = sum.add(nz(d.getAttributionPercent()));
        }
        return sum;
    }

    /** 百分数展示（去尾零，与 demo 原始 number 插值同口径） */
    private String plainPercent(BigDecimal value) {
        return value.signum() == 0 ? "0" : value.stripTrailingZeros().toPlainString();
    }

    private FePartnerOffPortalDeal requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("门户外报备 id 不能为空");
        }
        FePartnerOffPortalDeal entity = offPortalDealRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireSource(String source) {
        if (!PartnerDealSourceEnum.isValid(source)) {
            throw new ServiceException("报备来源不正确，应为 email/link/im");
        }
    }

    private void requireAttributionType(String type) {
        if (!PartnerDealAttributionEnum.isValid(type)) {
            throw new ServiceException("归因类型不正确，应为 sourced/influenced");
        }
    }

    private void requirePercentRange(BigDecimal percent) {
        if (percent.signum() < 0 || percent.compareTo(HUNDRED) > 0) {
            throw new ServiceException("归因比例需在 0% ~ 100% 之间");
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

    private BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private void fillOwnerFromLogin(FePartnerOffPortalDeal e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerOffPortalDeal e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerOffPortalDeal e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}