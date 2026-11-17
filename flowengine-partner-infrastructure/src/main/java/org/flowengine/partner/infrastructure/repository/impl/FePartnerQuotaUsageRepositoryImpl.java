package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.entity.FePartnerQuotaUsage;
import org.flowengine.partner.domain.repository.FePartnerQuotaUsageRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerQuotaUsagePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerQuotaUsageConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerQuotaUsageMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 配额占用/释放流水仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：只追加；列表 create_time DESC, id DESC；countOccupy 与部分唯一索引同口径。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerQuotaUsageRepositoryImpl implements FePartnerQuotaUsageRepository {

    private final FePartnerQuotaUsageMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String TYPE_OCCUPY = "occupy";

    @Override
    public List<FePartnerQuotaUsage> selectByQuotaId(Long quotaId) {
        LambdaQueryWrapper<FePartnerQuotaUsagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQuotaUsagePO::getDelFlag, NOT_DELETED)
                .eq(FePartnerQuotaUsagePO::getQuotaId, quotaId)
                .orderByDesc(FePartnerQuotaUsagePO::getCreateTime)
                .orderByDesc(FePartnerQuotaUsagePO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerQuotaUsageConverter::toDomain).toList();
    }

    @Override
    public long countOccupy(Long quotaId, String orderNo) {
        LambdaQueryWrapper<FePartnerQuotaUsagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerQuotaUsagePO::getDelFlag, NOT_DELETED)
                .eq(FePartnerQuotaUsagePO::getQuotaId, quotaId)
                .eq(FePartnerQuotaUsagePO::getOrderNo, orderNo)
                .eq(FePartnerQuotaUsagePO::getType, TYPE_OCCUPY);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    @Override
    public Long insert(FePartnerQuotaUsage entity) {
        FePartnerQuotaUsagePO po = FePartnerQuotaUsageConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }
}
