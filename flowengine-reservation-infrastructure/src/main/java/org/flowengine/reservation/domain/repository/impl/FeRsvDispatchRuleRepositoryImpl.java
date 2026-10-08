package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvDispatchRule;
import org.flowengine.reservation.domain.repository.FeRsvDispatchRuleRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvDispatchRuleMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 派单规则仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvDispatchRuleRepositoryImpl implements FeRsvDispatchRuleRepository {

    private final FeRsvDispatchRuleMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public List<FeRsvDispatchRule> listEnabledByServiceId(Long serviceId) {
        if (serviceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvDispatchRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvDispatchRule::getServiceId, serviceId)
                .eq(FeRsvDispatchRule::getDelFlag, NOT_DELETED)
                .eq(FeRsvDispatchRule::getEnabled, "1")
                .orderByAsc(FeRsvDispatchRule::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvDispatchRule> listByServiceId(Long serviceId) {
        if (serviceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvDispatchRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvDispatchRule::getServiceId, serviceId)
                .eq(FeRsvDispatchRule::getDelFlag, NOT_DELETED)
                .orderByAsc(FeRsvDispatchRule::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public FeRsvDispatchRule selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvDispatchRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvDispatchRule::getId, id)
                .eq(FeRsvDispatchRule::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public int insert(FeRsvDispatchRule rule) {
        return mapper.insert(rule);
    }

    @Override
    public int update(FeRsvDispatchRule rule) {
        return mapper.updateById(rule);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvDispatchRule> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvDispatchRule::getId, id)
                .eq(FeRsvDispatchRule::getDelFlag, NOT_DELETED)
                .set(FeRsvDispatchRule::getDelFlag, DELETED)
                .set(FeRsvDispatchRule::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int advanceCursor(Long id, Long expect, Long next) {
        return mapper.advanceCursor(id, expect, next);
    }

    @Override
    public IPage<FeRsvDispatchRule> selectPage(IPage<FeRsvDispatchRule> page, String keyword) {
        LambdaQueryWrapper<FeRsvDispatchRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvDispatchRule::getDelFlag, NOT_DELETED)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvDispatchRule::getName, keyword)
                        .or().like(FeRsvDispatchRule::getMatchTags, keyword))
                .orderByAsc(FeRsvDispatchRule::getId);
        return mapper.selectPage(page, wrapper);
    }
}
