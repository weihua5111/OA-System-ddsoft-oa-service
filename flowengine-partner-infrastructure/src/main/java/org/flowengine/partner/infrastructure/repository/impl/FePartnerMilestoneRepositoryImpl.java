package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMilestone;
import org.flowengine.partner.domain.repository.FePartnerMilestoneRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerMilestonePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerMilestoneConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerMilestoneMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 商机里程碑仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：子资源无归属列，归属借父商机在应用层守卫；契约未定义 list 端点。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerMilestoneRepositoryImpl implements FePartnerMilestoneRepository {

    private final FePartnerMilestoneMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerMilestonePO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("name", FePartnerMilestonePO::getName),
            Map.entry("dueAt", FePartnerMilestonePO::getDueAt),
            Map.entry("status", FePartnerMilestonePO::getStatus),
            Map.entry("createTime", FePartnerMilestonePO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerMilestone> selectPage(int pageNum, int pageSize) {
        LambdaQueryWrapper<FePartnerMilestonePO> wrapper = new LambdaQueryWrapper<FePartnerMilestonePO>()
                .eq(FePartnerMilestonePO::getDelFlag, NOT_DELETED);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerMilestonePO::getId, FePartnerMilestonePO::getCreateTime);
        Page<FePartnerMilestonePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerMilestoneConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerMilestone selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerMilestonePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerMilestonePO::getId, id)
                .eq(FePartnerMilestonePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerMilestoneConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerMilestone entity) {
        FePartnerMilestonePO po = FePartnerMilestoneConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerMilestone entity) {
        return mapper.updateById(FePartnerMilestoneConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerMilestonePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerMilestonePO::getId, ids)
                .eq(FePartnerMilestonePO::getDelFlag, NOT_DELETED)
                .set(FePartnerMilestonePO::getDelFlag, DELETED)
                .set(FePartnerMilestonePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}