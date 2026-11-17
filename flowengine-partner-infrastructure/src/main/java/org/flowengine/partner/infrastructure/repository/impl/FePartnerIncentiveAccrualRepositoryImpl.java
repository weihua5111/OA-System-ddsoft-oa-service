package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentiveAccrual;
import org.flowengine.partner.domain.query.FePartnerIncentiveAccrualQuery;
import org.flowengine.partner.domain.repository.FePartnerIncentiveAccrualRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerIncentiveAccrualPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerIncentiveAccrualConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerIncentiveAccrualMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 激励计提单仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：列表 owner 收敛；覆盖/成本聚合走公司全量方法。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerIncentiveAccrualRepositoryImpl implements FePartnerIncentiveAccrualRepository {

    private final FePartnerIncentiveAccrualMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerIncentiveAccrualPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("partnerId", FePartnerIncentiveAccrualPO::getPartnerId),
            Map.entry("period", FePartnerIncentiveAccrualPO::getPeriod),
            Map.entry("baseAmount", FePartnerIncentiveAccrualPO::getBaseAmount),
            Map.entry("accrualAmount", FePartnerIncentiveAccrualPO::getAccrualAmount),
            Map.entry("payoutStatus", FePartnerIncentiveAccrualPO::getPayoutStatus),
            Map.entry("calcTime", FePartnerIncentiveAccrualPO::getCalcTime),
            Map.entry("createTime", FePartnerIncentiveAccrualPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerIncentiveAccrual> selectPage(int pageNum, int pageSize, FePartnerIncentiveAccrualQuery query) {
        LambdaQueryWrapper<FePartnerIncentiveAccrualPO> wrapper = new LambdaQueryWrapper<FePartnerIncentiveAccrualPO>()
                .eq(FePartnerIncentiveAccrualPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerIncentiveAccrualPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerIncentiveAccrualPO::getDeptId, query.getDeptId())
                .eq(query.getPolicyId() != null, FePartnerIncentiveAccrualPO::getPolicyId, query.getPolicyId())
                .eq(query.getPartnerId() != null, FePartnerIncentiveAccrualPO::getPartnerId, query.getPartnerId())
                .eq(StringUtils.isNotBlank(query.getPeriod()), FePartnerIncentiveAccrualPO::getPeriod, query.getPeriod())
                .eq(StringUtils.isNotBlank(query.getPayoutStatus()), FePartnerIncentiveAccrualPO::getPayoutStatus, query.getPayoutStatus());
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerIncentiveAccrualPO::getId, FePartnerIncentiveAccrualPO::getCreateTime);
        Page<FePartnerIncentiveAccrualPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerIncentiveAccrualConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerIncentiveAccrual selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerIncentiveAccrualPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerIncentiveAccrualPO::getId, id)
                .eq(FePartnerIncentiveAccrualPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerIncentiveAccrualConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerIncentiveAccrual> selectByPolicyId(Long policyId) {
        LambdaQueryWrapper<FePartnerIncentiveAccrualPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerIncentiveAccrualPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerIncentiveAccrualPO::getPolicyId, policyId)
                .orderByAsc(FePartnerIncentiveAccrualPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerIncentiveAccrualConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerIncentiveAccrual> selectByPartnerId(Long partnerId) {
        LambdaQueryWrapper<FePartnerIncentiveAccrualPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerIncentiveAccrualPO::getDelFlag, NOT_DELETED)
                .eq(FePartnerIncentiveAccrualPO::getPartnerId, partnerId)
                .orderByAsc(FePartnerIncentiveAccrualPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerIncentiveAccrualConverter::toDomain).toList();
    }

    @Override
    public List<FePartnerIncentiveAccrual> selectAll() {
        LambdaQueryWrapper<FePartnerIncentiveAccrualPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerIncentiveAccrualPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerIncentiveAccrualPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerIncentiveAccrualConverter::toDomain).toList();
    }

    @Override
    public int deleteByPolicyId(Long policyId) {
        if (policyId == null) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerIncentiveAccrualPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FePartnerIncentiveAccrualPO::getPolicyId, policyId)
                .eq(FePartnerIncentiveAccrualPO::getDelFlag, NOT_DELETED)
                .set(FePartnerIncentiveAccrualPO::getDelFlag, DELETED)
                .set(FePartnerIncentiveAccrualPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public Long insert(FePartnerIncentiveAccrual entity) {
        FePartnerIncentiveAccrualPO po = FePartnerIncentiveAccrualConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerIncentiveAccrual entity) {
        return mapper.updateById(FePartnerIncentiveAccrualConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerIncentiveAccrualPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerIncentiveAccrualPO::getId, ids)
                .eq(FePartnerIncentiveAccrualPO::getDelFlag, NOT_DELETED)
                .set(FePartnerIncentiveAccrualPO::getDelFlag, DELETED)
                .set(FePartnerIncentiveAccrualPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
