package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvSlotRule;
import org.flowengine.reservation.domain.repository.FeRsvSlotRuleRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvSlotRuleMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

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
        LambdaQueryWrapper<FeRsvSlotRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotRule::getServiceId, serviceId)
                .eq(FeRsvSlotRule::getDelFlag, NOT_DELETED)
                .eq(FeRsvSlotRule::getStatus, "0")
                // 先按 priority 降序（数值大的先生效），再按主键升序兜底：
                // 只按 priority 排序时，priority 相同的规则顺序由存储顺序决定，
                // 两次生成时段会得到不同结果，进而产生重复时段
                .orderByDesc(FeRsvSlotRule::getPriority)
                .orderByAsc(FeRsvSlotRule::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvSlotRule> listByServiceId(Long serviceId) {
        if (serviceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvSlotRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotRule::getServiceId, serviceId)
                .eq(FeRsvSlotRule::getDelFlag, NOT_DELETED)
                .orderByDesc(FeRsvSlotRule::getPriority)
                .orderByAsc(FeRsvSlotRule::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvSlotRule> listEffectiveOnDate(Long serviceId, Long resourceId, LocalDate date) {
        if (serviceId == null || date == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvSlotRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotRule::getServiceId, serviceId)
                .eq(FeRsvSlotRule::getDelFlag, NOT_DELETED)
                .eq(FeRsvSlotRule::getStatus, "0")
                // 只取服务级与该资源级两种，resource_id 为其它资源的不生效
                .and(w -> w.isNull(FeRsvSlotRule::getResourceId)
                        .or(resourceId != null, i -> i.eq(FeRsvSlotRule::getResourceId, resourceId)))
                // date_from/date_to 为空表示不限，必须显式补 isNull 分支：
                // 直接 ge/le 会把 NULL 行判为不满足，从而漏掉「无起止上限」的长期规则
                .and(w -> w.isNull(FeRsvSlotRule::getDateFrom).or().ge(FeRsvSlotRule::getDateFrom, date))
                .and(w -> w.isNull(FeRsvSlotRule::getDateTo).or().le(FeRsvSlotRule::getDateTo, date))
                .orderByDesc(FeRsvSlotRule::getPriority)
                .orderByAsc(FeRsvSlotRule::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public FeRsvSlotRule selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvSlotRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotRule::getId, id)
                .eq(FeRsvSlotRule::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public int insert(FeRsvSlotRule rule) {
        return mapper.insert(rule);
    }

    @Override
    public int update(FeRsvSlotRule rule) {
        return mapper.updateById(rule);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvSlotRule> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvSlotRule::getId, id)
                .eq(FeRsvSlotRule::getDelFlag, NOT_DELETED)
                .set(FeRsvSlotRule::getDelFlag, DELETED)
                .set(FeRsvSlotRule::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public IPage<FeRsvSlotRule> selectPage(IPage<FeRsvSlotRule> page, String keyword) {
        LambdaQueryWrapper<FeRsvSlotRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlotRule::getDelFlag, NOT_DELETED)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvSlotRule::getRuleName, keyword)
                        .or().like(FeRsvSlotRule::getWeekdays, keyword))
                .orderByDesc(FeRsvSlotRule::getPriority)
                .orderByAsc(FeRsvSlotRule::getId);
        return mapper.selectPage(page, wrapper);
    }
}
