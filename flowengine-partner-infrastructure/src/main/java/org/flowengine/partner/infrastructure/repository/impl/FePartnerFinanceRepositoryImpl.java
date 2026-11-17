package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.entity.FePartnerFinance;
import org.flowengine.partner.domain.repository.FePartnerFinanceRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerFinancePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerFinanceConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerFinanceMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 伙伴财务快照仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：投影只读 ⇒ 仅 selectByPartnerIds；派生健康度排序/分页由服务层内存负责。
 * partnerIds null 不收敛（全部未删除）；空列表直接返回空（避免 IN () 非法 SQL）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerFinanceRepositoryImpl implements FePartnerFinanceRepository {

    private final FePartnerFinanceMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public List<FePartnerFinance> selectByPartnerIds(List<Long> partnerIds) {
        if (partnerIds != null && partnerIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerFinancePO> wrapper = new LambdaQueryWrapper<FePartnerFinancePO>()
                .eq(FePartnerFinancePO::getDelFlag, NOT_DELETED)
                .in(partnerIds != null, FePartnerFinancePO::getPartnerId, partnerIds)
                .orderByAsc(FePartnerFinancePO::getPartnerId);
        return mapper.selectList(wrapper).stream().map(FePartnerFinanceConverter::toDomain).toList();
    }
}