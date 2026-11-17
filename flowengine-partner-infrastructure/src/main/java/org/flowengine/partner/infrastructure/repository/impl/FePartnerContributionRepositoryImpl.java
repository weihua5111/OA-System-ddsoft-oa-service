package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.entity.FePartnerContribution;
import org.flowengine.partner.domain.repository.FePartnerContributionRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerContributionPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerContributionConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerContributionMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 伙伴采购贡献仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：投影只读 ⇒ 仅 selectByPartnerIds；RFM/强度/风险派生与排序/分页由服务层内存负责。
 * partnerIds null 不收敛（全部未删除）；空列表直接返回空（避免 IN () 非法 SQL）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerContributionRepositoryImpl implements FePartnerContributionRepository {

    private final FePartnerContributionMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public List<FePartnerContribution> selectByPartnerIds(List<Long> partnerIds) {
        if (partnerIds != null && partnerIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerContributionPO> wrapper = new LambdaQueryWrapper<FePartnerContributionPO>()
                .eq(FePartnerContributionPO::getDelFlag, NOT_DELETED)
                .in(partnerIds != null, FePartnerContributionPO::getPartnerId, partnerIds)
                .orderByAsc(FePartnerContributionPO::getPartnerId);
        return mapper.selectList(wrapper).stream().map(FePartnerContributionConverter::toDomain).toList();
    }
}