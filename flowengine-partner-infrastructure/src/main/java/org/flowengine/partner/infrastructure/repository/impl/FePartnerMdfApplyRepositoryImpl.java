package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMdfApply;
import org.flowengine.partner.domain.query.FePartnerMdfApplyQuery;
import org.flowengine.partner.domain.repository.FePartnerMdfApplyRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerMdfApplyPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerMdfApplyConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerMdfApplyMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * MDF 申请仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：owner/dept 范围过滤值由应用服务经 PartnerDataScopeResolver 收敛后传入。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerMdfApplyRepositoryImpl implements FePartnerMdfApplyRepository {

    private final FePartnerMdfApplyMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerMdfApplyPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("dealer", FePartnerMdfApplyPO::getDealer),
            Map.entry("activity", FePartnerMdfApplyPO::getActivity),
            Map.entry("amount", FePartnerMdfApplyPO::getAmount),
            Map.entry("status", FePartnerMdfApplyPO::getStatus),
            Map.entry("createTime", FePartnerMdfApplyPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerMdfApply> selectPage(int pageNum, int pageSize, FePartnerMdfApplyQuery query) {
        LambdaQueryWrapper<FePartnerMdfApplyPO> wrapper = new LambdaQueryWrapper<FePartnerMdfApplyPO>()
                .eq(FePartnerMdfApplyPO::getDelFlag, NOT_DELETED)
                .eq(query.getOwnerId() != null, FePartnerMdfApplyPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerMdfApplyPO::getDeptId, query.getDeptId())
                .eq(StringUtils.isNotBlank(query.getStatus()), FePartnerMdfApplyPO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerMdfApplyPO::getDealer, query.getKeyword())
                        .or().like(FePartnerMdfApplyPO::getActivity, query.getKeyword()));
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerMdfApplyPO::getId, FePartnerMdfApplyPO::getCreateTime);
        Page<FePartnerMdfApplyPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerMdfApplyConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerMdfApply selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerMdfApplyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerMdfApplyPO::getId, id)
                .eq(FePartnerMdfApplyPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerMdfApplyConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerMdfApply entity) {
        FePartnerMdfApplyPO po = FePartnerMdfApplyConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerMdfApply entity) {
        return mapper.updateById(FePartnerMdfApplyConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerMdfApplyPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerMdfApplyPO::getId, ids)
                .eq(FePartnerMdfApplyPO::getDelFlag, NOT_DELETED)
                .set(FePartnerMdfApplyPO::getDelFlag, DELETED)
                .set(FePartnerMdfApplyPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
