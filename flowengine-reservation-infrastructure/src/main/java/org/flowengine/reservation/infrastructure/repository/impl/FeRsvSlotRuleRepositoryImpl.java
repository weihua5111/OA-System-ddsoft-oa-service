package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvSlotRule;
import org.flowengine.reservation.domain.repository.FeRsvSlotRuleRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvSlotRuleMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvSlotRuleConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.reservation.infrastructure.persistence.FeRsvSlotRulePO;

/**
 * 时段规则仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvSlotRuleRepositoryImpl implements FeRsvSlotRuleRepository {

    private final FeRsvSlotRuleMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public List<FeRsvSlotRule> listEnabledByServiceId(Long serviceId) {
        if (serviceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvSlotRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotRulePO::getServiceId, serviceId)
                .eq(FeRsvSlotRulePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvSlotRulePO::getStatus, "0")
                // 先按 priority 降序（数值大的先生效），再按主键升序兜底：
                // 只按 priority 排序时，priority 相同的规则顺序由存储顺序决定，
                // 两次生成时段会得到不同结果，进而产生重复时段
                .orderByDesc(FeRsvSlotRulePO::getPriority)
                .orderByAsc(FeRsvSlotRulePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvSlotRuleConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvSlotRule> listByServiceId(Long serviceId) {
        if (serviceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvSlotRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotRulePO::getServiceId, serviceId)
                .eq(FeRsvSlotRulePO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeRsvSlotRulePO::getPriority)
                .orderByAsc(FeRsvSlotRulePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvSlotRuleConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvSlotRule> listEffectiveOnDate(Long serviceId, Long resourceId, LocalDate date) {
        if (serviceId == null || date == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvSlotRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotRulePO::getServiceId, serviceId)
                .eq(FeRsvSlotRulePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvSlotRulePO::getStatus, "0")
                // 只取服务级与该资源级两种，resource_id 为其它资源的不生效
                .and(w -> w.isNull(FeRsvSlotRulePO::getResourceId)
                        .or(resourceId != null, i -> i.eq(FeRsvSlotRulePO::getResourceId, resourceId)))
                // date_from/date_to 为空表示不限，必须显式补 isNull 分支：
                // 直接 ge/le 会把 NULL 行判为不满足，从而漏掉「无起止上限」的长期规则
                .and(w -> w.isNull(FeRsvSlotRulePO::getDateFrom).or().ge(FeRsvSlotRulePO::getDateFrom, date))
                .and(w -> w.isNull(FeRsvSlotRulePO::getDateTo).or().le(FeRsvSlotRulePO::getDateTo, date))
                .orderByDesc(FeRsvSlotRulePO::getPriority)
                .orderByAsc(FeRsvSlotRulePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvSlotRuleConverter::toDomain).toList();
    }

    @Override
    public FeRsvSlotRule selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvSlotRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotRulePO::getId, id)
                .eq(FeRsvSlotRulePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvSlotRuleConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int insert(FeRsvSlotRule rule) {
        return mapper.insert(FeRsvSlotRuleConverter.toPO(rule));
    }

    @Override
    public int update(FeRsvSlotRule rule) {
        return mapper.updateById(FeRsvSlotRuleConverter.toPO(rule));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvSlotRulePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvSlotRulePO::getId, id)
                .eq(FeRsvSlotRulePO::getDelFlag, NOT_DELETED)
                .set(FeRsvSlotRulePO::getDelFlag, DELETED)
                .set(FeRsvSlotRulePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvSlotRuleConverter.toPO(null), wrapper);
    }

    @Override
    public PageResult<FeRsvSlotRule> selectPage(int pageNum, int pageSize, String keyword) {
        LambdaQueryWrapper<FeRsvSlotRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotRulePO::getDelFlag, NOT_DELETED)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvSlotRulePO::getRuleName, keyword)
                        .or().like(FeRsvSlotRulePO::getWeekdays, keyword))
                .orderByDesc(FeRsvSlotRulePO::getPriority)
                .orderByAsc(FeRsvSlotRulePO::getId);
        Page<FeRsvSlotRulePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvSlotRuleConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }
}
