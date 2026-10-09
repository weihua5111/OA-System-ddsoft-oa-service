package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvDispatchRule;
import org.flowengine.reservation.domain.repository.FeRsvDispatchRuleRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvDispatchRuleMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvDispatchRuleConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.reservation.infrastructure.persistence.FeRsvDispatchRulePO;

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
        LambdaQueryWrapper<FeRsvDispatchRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvDispatchRulePO::getServiceId, serviceId)
                .eq(FeRsvDispatchRulePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvDispatchRulePO::getEnabled, "1")
                .orderByAsc(FeRsvDispatchRulePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvDispatchRuleConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvDispatchRule> listByServiceId(Long serviceId) {
        if (serviceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvDispatchRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvDispatchRulePO::getServiceId, serviceId)
                .eq(FeRsvDispatchRulePO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeRsvDispatchRulePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvDispatchRuleConverter::toDomain).toList();
    }

    @Override
    public FeRsvDispatchRule selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvDispatchRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvDispatchRulePO::getId, id)
                .eq(FeRsvDispatchRulePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvDispatchRuleConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int insert(FeRsvDispatchRule rule) {
        return mapper.insert(FeRsvDispatchRuleConverter.toPO(rule));
    }

    @Override
    public int update(FeRsvDispatchRule rule) {
        return mapper.updateById(FeRsvDispatchRuleConverter.toPO(rule));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvDispatchRulePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvDispatchRulePO::getId, id)
                .eq(FeRsvDispatchRulePO::getDelFlag, NOT_DELETED)
                .set(FeRsvDispatchRulePO::getDelFlag, DELETED)
                .set(FeRsvDispatchRulePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvDispatchRuleConverter.toPO(null), wrapper);
    }

    @Override
    public int advanceCursor(Long id, Long expect, Long next) {
        return mapper.advanceCursor(id, expect, next);
    }

    @Override
    public PageResult<FeRsvDispatchRule> selectPage(int pageNum, int pageSize, String keyword) {
        LambdaQueryWrapper<FeRsvDispatchRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvDispatchRulePO::getDelFlag, NOT_DELETED)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvDispatchRulePO::getName, keyword)
                        .or().like(FeRsvDispatchRulePO::getMatchTags, keyword))
                .orderByAsc(FeRsvDispatchRulePO::getId);
        Page<FeRsvDispatchRulePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvDispatchRuleConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }
}
