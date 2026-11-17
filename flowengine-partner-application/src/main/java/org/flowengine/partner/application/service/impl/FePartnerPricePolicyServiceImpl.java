package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerPricePolicyCmd;
import org.flowengine.partner.application.service.FePartnerPricePolicyService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPricePolicy;
import org.flowengine.partner.domain.query.FePartnerPricePolicyQuery;
import org.flowengine.partner.domain.repository.FePartnerPricePolicyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 价格政策应用服务实现（契约 03 卷通用资源 pricePolicy / 附录 A.36，company 档）。
 * 20261116-chenweihua：只注入 Repository 端口；价格政策跨分公司统一，
 * 无归属列、分页与单条操作均不做 scope 收敛（豁免理由见接口注释）。
 *
 * <p>必填口径按 DDL NN 列（product），五档价格缺省 0；修改部分更新 + version 乐观锁。</p>
 */
@Slf4j
@Service("partnerPricePolicyService")
@RequiredArgsConstructor
public class FePartnerPricePolicyServiceImpl implements FePartnerPricePolicyService {

    private final FePartnerPricePolicyRepository pricePolicyRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "价格政策不存在或已删除";

    @Override
    public PageResult<FePartnerPricePolicy> page(int pageNum, int pageSize, FePartnerPricePolicyQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerPricePolicyQuery q = query == null ? new FePartnerPricePolicyQuery() : query;
        return pricePolicyRepository.page(pn, ps, q.getKeyword(), q.getSort(), q.getOrderDirection());
    }

    @Override
    public FePartnerPricePolicy detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerPricePolicyCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("价格政策信息不能为空");
        }
        requireText(cmd.getProduct(), "产品为必填项");

        FePartnerPricePolicy entity = new FePartnerPricePolicy();
        entity.setProduct(cmd.getProduct().trim());
        entity.setFactory(cmd.getFactory() == null ? BigDecimal.ZERO : cmd.getFactory());
        entity.setWholesale(cmd.getWholesale() == null ? BigDecimal.ZERO : cmd.getWholesale());
        entity.setDistribution(cmd.getDistribution() == null ? BigDecimal.ZERO : cmd.getDistribution());
        entity.setRetail(cmd.getRetail() == null ? BigDecimal.ZERO : cmd.getRetail());
        entity.setMinPrice(cmd.getMinPrice() == null ? BigDecimal.ZERO : cmd.getMinPrice());
        entity.setVersion(1);
        stampCreate(entity);
        return pricePolicyRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerPricePolicyCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("价格政策 id 不能为空");
        }
        FePartnerPricePolicy entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getProduct() != null) {
            requireText(cmd.getProduct(), "产品为必填项");
            entity.setProduct(cmd.getProduct().trim());
        }
        if (cmd.getFactory() != null) {
            entity.setFactory(cmd.getFactory());
        }
        if (cmd.getWholesale() != null) {
            entity.setWholesale(cmd.getWholesale());
        }
        if (cmd.getDistribution() != null) {
            entity.setDistribution(cmd.getDistribution());
        }
        if (cmd.getRetail() != null) {
            entity.setRetail(cmd.getRetail());
        }
        if (cmd.getMinPrice() != null) {
            entity.setMinPrice(cmd.getMinPrice());
        }
        stampUpdate(entity);
        if (pricePolicyRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的价格政策");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        pricePolicyRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerPricePolicy requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("价格政策 id 不能为空");
        }
        FePartnerPricePolicy entity = pricePolicyRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return entity;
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

    private void stampCreate(FePartnerPricePolicy e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPricePolicy e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}