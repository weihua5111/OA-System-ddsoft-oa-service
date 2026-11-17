package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerMarketingCampaignCmd;
import org.flowengine.partner.application.service.FePartnerMarketingCampaignService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMarketingCampaign;
import org.flowengine.partner.domain.enums.PartnerCampaignStatusEnum;
import org.flowengine.partner.domain.enums.PartnerCampaignTypeEnum;
import org.flowengine.partner.domain.query.FePartnerMarketingCampaignQuery;
import org.flowengine.partner.domain.repository.FePartnerMarketingCampaignRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 联合营销活动应用服务实现（契约 04 卷 §4.5 / 附录 A.55，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；create 强制 usedAmount/leads/conversion=0
 * （契约 §4.5 由后端算，不收前端值）；通用 update 接受这三个统计字段（运维修正口径，§4.9 注明）。
 * settle 核销结算 → settled（无前置守卫，demo 同源）；修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerMarketingCampaignService")
@RequiredArgsConstructor
public class FePartnerMarketingCampaignServiceImpl implements FePartnerMarketingCampaignService {

    private final FePartnerMarketingCampaignRepository marketingCampaignRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "联合营销活动不存在或已删除";
    private static final String SCOPE_LABEL = "联合营销活动";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Override
    public PageResult<FePartnerMarketingCampaign> page(int pageNum, int pageSize, FePartnerMarketingCampaignQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerMarketingCampaignQuery q = query == null ? new FePartnerMarketingCampaignQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return marketingCampaignRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerMarketingCampaign detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerMarketingCampaignCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("联合营销活动信息不能为空");
        }
        requireText(cmd.getName(), "活动名称为必填项");
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请选择伙伴");
        }
        requireText(cmd.getType(), "活动类型为必填项");
        requireType(cmd.getType().trim());
        requireText(cmd.getStartDate(), "开始日期为必填项");
        requireDate(cmd.getStartDate(), "开始日期");
        requireText(cmd.getEndDate(), "结束日期为必填项");
        requireDate(cmd.getEndDate(), "结束日期");
        String status = StringUtils.isBlank(cmd.getStatus()) ? "draft" : cmd.getStatus().trim();
        requireStatus(status);

        FePartnerMarketingCampaign entity = new FePartnerMarketingCampaign();
        entity.setName(cmd.getName().trim());
        entity.setPartnerId(cmd.getPartnerId());
        entity.setType(cmd.getType().trim());
        entity.setBudget(cmd.getBudget() == null ? BigDecimal.ZERO : cmd.getBudget());
        // 契约 §4.5：统计字段由后端算，create 强制 0，不收前端传值
        entity.setUsedAmount(BigDecimal.ZERO);
        entity.setLeads(0);
        entity.setConversion(BigDecimal.ZERO);
        entity.setStatus(status);
        entity.setStartDate(cmd.getStartDate().trim());
        entity.setEndDate(cmd.getEndDate().trim());
        entity.setOwner(cmd.getOwner() == null ? "" : cmd.getOwner().trim());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return marketingCampaignRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerMarketingCampaignCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("联合营销活动 id 不能为空");
        }
        FePartnerMarketingCampaign entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getName() != null) {
            requireText(cmd.getName(), "活动名称为必填项");
            entity.setName(cmd.getName().trim());
        }
        if (cmd.getPartnerId() != null) {
            entity.setPartnerId(cmd.getPartnerId());
        }
        if (cmd.getType() != null) {
            requireText(cmd.getType(), "活动类型为必填项");
            requireType(cmd.getType().trim());
            entity.setType(cmd.getType().trim());
        }
        if (cmd.getBudget() != null) {
            entity.setBudget(cmd.getBudget());
        }
        if (cmd.getUsedAmount() != null) {
            entity.setUsedAmount(cmd.getUsedAmount());
        }
        if (cmd.getStatus() != null) {
            requireStatus(cmd.getStatus().trim());
            entity.setStatus(cmd.getStatus().trim());
        }
        if (cmd.getStartDate() != null) {
            requireText(cmd.getStartDate(), "开始日期为必填项");
            requireDate(cmd.getStartDate(), "开始日期");
            entity.setStartDate(cmd.getStartDate().trim());
        }
        if (cmd.getEndDate() != null) {
            requireText(cmd.getEndDate(), "结束日期为必填项");
            requireDate(cmd.getEndDate(), "结束日期");
            entity.setEndDate(cmd.getEndDate().trim());
        }
        if (cmd.getLeads() != null) {
            entity.setLeads(cmd.getLeads());
        }
        if (cmd.getConversion() != null) {
            entity.setConversion(cmd.getConversion());
        }
        if (cmd.getOwner() != null) {
            entity.setOwner(cmd.getOwner().trim());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (marketingCampaignRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的联合营销活动");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        marketingCampaignRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void settle(Long id) {
        FePartnerMarketingCampaign entity = requireExists(id);
        entity.setStatus("settled");
        stampUpdate(entity);
        if (marketingCampaignRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 私有辅助 ====================

    private FePartnerMarketingCampaign requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("联合营销活动 id 不能为空");
        }
        FePartnerMarketingCampaign entity = marketingCampaignRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireType(String type) {
        if (!PartnerCampaignTypeEnum.isValid(type)) {
            throw new ServiceException("活动类型不正确，应为 tcma/mdf_coop");
        }
    }

    private void requireStatus(String status) {
        if (!PartnerCampaignStatusEnum.isValid(status)) {
            throw new ServiceException("活动状态不正确，应为 draft/running/settled/closed");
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

    private void fillOwnerFromLogin(FePartnerMarketingCampaign e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerMarketingCampaign e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerMarketingCampaign e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}