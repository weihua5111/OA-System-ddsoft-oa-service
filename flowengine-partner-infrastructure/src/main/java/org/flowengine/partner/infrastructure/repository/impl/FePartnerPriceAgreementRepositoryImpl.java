package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceAgreement;
import org.flowengine.partner.domain.repository.FePartnerPriceAgreementRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPriceAgreementPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPriceAgreementConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPriceAgreementMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 价格协议仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@Repository
@RequiredArgsConstructor
public class FePartnerPriceAgreementRepositoryImpl implements FePartnerPriceAgreementRepository {

    private static final Map<String, SFunction<FePartnerPriceAgreementPO, ?>> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("material", FePartnerPriceAgreementPO::getMaterial);
        SORT_WHITELIST.put("supplier", FePartnerPriceAgreementPO::getSupplier);
        SORT_WHITELIST.put("price", FePartnerPriceAgreementPO::getPrice);
        SORT_WHITELIST.put("validTo", FePartnerPriceAgreementPO::getValidTo);
    }

    private final FePartnerPriceAgreementMapper mapper;

    @Override
    public PageResult<FePartnerPriceAgreement> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                                    String material, String supplier, String sort, String orderDirection) {
        LambdaQueryWrapper<FePartnerPriceAgreementPO> wrapper = new LambdaQueryWrapper<FePartnerPriceAgreementPO>()
            .eq(FePartnerPriceAgreementPO::getDelFlag, "0")
            .eq(ownerId != null, FePartnerPriceAgreementPO::getOwnerId, ownerId)
            .eq(deptId != null, FePartnerPriceAgreementPO::getDeptId, deptId)
            .like(material != null && !material.isBlank(), FePartnerPriceAgreementPO::getMaterial, material)
            .like(supplier != null && !supplier.isBlank(), FePartnerPriceAgreementPO::getSupplier, supplier);
        PartnerSortSupport.apply(wrapper, sort, orderDirection, SORT_WHITELIST,
            FePartnerPriceAgreementPO::getId, FePartnerPriceAgreementPO::getValidTo);
        IPage<FePartnerPriceAgreementPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<FePartnerPriceAgreement> rows = page.getRecords().stream().map(FePartnerPriceAgreementConverter::toDomain).toList();
        return PageResult.of(rows, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPriceAgreement selectById(Long id) {
        if (id == null) {
            return null;
        }
        FePartnerPriceAgreementPO po = mapper.selectOne(new LambdaQueryWrapper<FePartnerPriceAgreementPO>()
            .eq(FePartnerPriceAgreementPO::getId, id)
            .eq(FePartnerPriceAgreementPO::getDelFlag, "0"));
        return FePartnerPriceAgreementConverter.toDomain(po);
    }

    @Override
    public Long insert(FePartnerPriceAgreement entity) {
        FePartnerPriceAgreementPO persisted = FePartnerPriceAgreementConverter.toPO(entity);
        mapper.insert(persisted);
        return persisted.getId();
    }

    @Override
    public int update(FePartnerPriceAgreement entity) {
        return mapper.updateById(FePartnerPriceAgreementConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.update(null, new LambdaUpdateWrapper<FePartnerPriceAgreementPO>()
            .set(FePartnerPriceAgreementPO::getDelFlag, "1")
            .in(FePartnerPriceAgreementPO::getId, ids)
            .eq(FePartnerPriceAgreementPO::getDelFlag, "0"));
    }
}