package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.entity.FePartnerPriceRebatePolicy;
import org.flowengine.partner.domain.repository.FePartnerPriceRebatePolicyRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPriceRebatePolicyPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPriceRebatePolicyConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPriceRebatePolicyMapper;
import org.springframework.stereotype.Repository;

/**
 * 返利政策仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：政策主数据由迁移种子维护，契约无政策 CRUD/list 端点，只暴露按主键读。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPriceRebatePolicyRepositoryImpl implements FePartnerPriceRebatePolicyRepository {

    private final FePartnerPriceRebatePolicyMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public FePartnerPriceRebatePolicy selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPriceRebatePolicyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPriceRebatePolicyPO::getId, id)
                .eq(FePartnerPriceRebatePolicyPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPriceRebatePolicyConverter.toDomain(mapper.selectOne(wrapper));
    }
}