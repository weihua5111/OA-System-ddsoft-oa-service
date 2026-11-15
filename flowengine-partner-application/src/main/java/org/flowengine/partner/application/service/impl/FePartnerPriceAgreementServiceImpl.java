package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerPriceAgreementCmd;
import org.flowengine.partner.application.service.FePartnerPriceAgreementService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceAgreement;
import org.flowengine.partner.domain.query.FePartnerPriceAgreementQuery;
import org.flowengine.partner.domain.repository.FePartnerPriceAgreementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 价格协议应用服务实现（契约 02 卷 §2.1 通用资源 priceAgreement / 附录 A.20）。
 *
 * <p>只注入 Repository 端口（00 卷分层铁律）。必填口径以 demo/srm-schema.ts paFields
 * 的 required 为准（文案「{label}为必填项」，与 PvEntity 表单校验一致）；
 * 金额万元、税率 0–1（00 卷铁律，demo 种子元/百分比由前端适配层换算）。
 * 无状态字段；修改部分更新（null 字段不改）+ version 乐观锁。</p>
 *
 * @author flowengine
 */
@Slf4j
@Service("partnerPriceAgreementService")
@RequiredArgsConstructor
public class FePartnerPriceAgreementServiceImpl implements FePartnerPriceAgreementService {

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "价格协议不存在或已删除";
    private static final String SCOPE_LABEL = "价格协议";
    private static final String DEFAULT_CURRENCY = "CNY";
    private static final BigDecimal TAX_RATE_MAX = new BigDecimal("0.13");

    private final FePartnerPriceAgreementRepository priceAgreementRepository;

    @Override
    public PageResult<FePartnerPriceAgreement> page(int pageNum, int pageSize, FePartnerPriceAgreementQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerPriceAgreementQuery q = query == null ? new FePartnerPriceAgreementQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return priceAgreementRepository.page(pn, ps, q.getOwnerId(), q.getDeptId(),
                q.getMaterial(), q.getSupplier(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerPriceAgreement detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerPriceAgreementCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("价格协议信息不能为空");
        }
        requireText(cmd.getMaterial(), "物料为必填项");
        requireText(cmd.getSupplier(), "供应商为必填项");
        if (cmd.getPrice() == null) {
            throw new ServiceException("含税价为必填项");
        }
        requireText(cmd.getValidTo(), "有效期至为必填项");
        validatePrice(cmd.getPrice());
        validateTaxRate(cmd.getTaxRate());

        FePartnerPriceAgreement entity = new FePartnerPriceAgreement();
        entity.setId(SnowflakeIdUtils.nextId());
        entity.setMaterial(cmd.getMaterial().trim());
        entity.setSupplier(cmd.getSupplier().trim());
        entity.setPrice(cmd.getPrice());
        entity.setTaxRate(cmd.getTaxRate() == null ? BigDecimal.ZERO : cmd.getTaxRate());
        entity.setCurrency(StringUtils.isBlank(cmd.getCurrency()) ? DEFAULT_CURRENCY : cmd.getCurrency().trim());
        entity.setTier(cmd.getTier());
        entity.setValidFrom(cmd.getValidFrom());
        entity.setValidTo(cmd.getValidTo());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwner(entity, cmd.getOwnerId(), cmd.getOwnerName(), cmd.getDeptId(), cmd.getDeptName());
        stampCreate(entity);
        priceAgreementRepository.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerPriceAgreementCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("价格协议 id 不能为空");
        }
        FePartnerPriceAgreement entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getMaterial() != null) {
            requireText(cmd.getMaterial(), "物料为必填项");
            entity.setMaterial(cmd.getMaterial().trim());
        }
        if (cmd.getSupplier() != null) {
            requireText(cmd.getSupplier(), "供应商为必填项");
            entity.setSupplier(cmd.getSupplier().trim());
        }
        if (cmd.getPrice() != null) {
            validatePrice(cmd.getPrice());
            entity.setPrice(cmd.getPrice());
        }
        if (cmd.getTaxRate() != null) {
            validateTaxRate(cmd.getTaxRate());
            entity.setTaxRate(cmd.getTaxRate());
        }
        if (cmd.getCurrency() != null) {
            entity.setCurrency(StringUtils.isBlank(cmd.getCurrency()) ? DEFAULT_CURRENCY : cmd.getCurrency().trim());
        }
        if (cmd.getTier() != null) {
            entity.setTier(cmd.getTier());
        }
        if (StringUtils.isNotBlank(cmd.getValidFrom())) {
            entity.setValidFrom(cmd.getValidFrom());
        }
        if (cmd.getValidTo() != null) {
            requireText(cmd.getValidTo(), "有效期至为必填项");
            entity.setValidTo(cmd.getValidTo());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (priceAgreementRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的价格协议");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        priceAgreementRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerPriceAgreement requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("价格协议 id 不能为空");
        }
        FePartnerPriceAgreement entity = priceAgreementRepository.selectById(id);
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

    private void validatePrice(BigDecimal price) {
        if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("含税价不能为负");
        }
    }

    private void validateTaxRate(BigDecimal taxRate) {
        if (taxRate != null && (taxRate.compareTo(BigDecimal.ZERO) < 0 || taxRate.compareTo(TAX_RATE_MAX) > 0)) {
            throw new ServiceException("税率须在 0 ~ 0.13 之间");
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

    private void fillOwner(FePartnerPriceAgreement e, Long ownerId, String ownerName, Long deptId, String deptName) {
        e.setOwnerId(ownerId != null ? ownerId : PartnerAudit.userId());
        e.setDeptId(deptId != null ? deptId : PartnerAudit.deptId());
        e.setOwnerName(StringUtils.isNotBlank(ownerName) ? ownerName : PartnerAudit.nickName());
        e.setDeptName(StringUtils.isNotBlank(deptName) ? deptName : PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerPriceAgreement e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPriceAgreement e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}