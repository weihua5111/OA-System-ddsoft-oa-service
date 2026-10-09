package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvServiceRule;
import org.flowengine.reservation.domain.repository.FeRsvServiceRuleRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvServiceRuleMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvServiceRuleConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceRulePO;

/**
 * 服务规则仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvServiceRuleRepositoryImpl implements FeRsvServiceRuleRepository {

    private final FeRsvServiceRuleMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public List<FeRsvServiceRule> listByServiceId(Long serviceId) {
        if (serviceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvServiceRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceRulePO::getServiceId, serviceId)
                .eq(FeRsvServiceRulePO::getDelFlag, NOT_DELETED)
// 服务级（resource_id 为空）排在最前：PG 在 ASC 时把 NULL 排最后，
        // 所以这里用 DESC 让 null 上浮，保证后台列表里"默认规则"总是第一条
        .orderByDesc(FeRsvServiceRulePO::getResourceId)
                .orderByAsc(FeRsvServiceRulePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvServiceRuleConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvServiceRule> listByResourceId(Long serviceId, Long resourceId) {
        if (serviceId == null || resourceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvServiceRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceRulePO::getServiceId, serviceId)
                .eq(FeRsvServiceRulePO::getResourceId, resourceId)
                .eq(FeRsvServiceRulePO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeRsvServiceRulePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvServiceRuleConverter::toDomain).toList();
    }

    @Override
    public FeRsvServiceRule resolveEffective(Long serviceId, Long resourceId) {
        if (serviceId == null) {
            return null;
        }
        FeRsvServiceRule serviceLevel = null;
        for (FeRsvServiceRule rule : listByServiceId(serviceId)) {
            if (rule.getResourceId() == null) {
                serviceLevel = rule;
                break;
            }
        }
        if (resourceId == null) {
            return serviceLevel;
        }
        List<FeRsvServiceRule> resourceLevel = listByResourceId(serviceId, resourceId);
        if (resourceLevel.isEmpty()) {
            return serviceLevel;
        }
        FeRsvServiceRule override = resourceLevel.get(0);
        if (serviceLevel == null) {
            // 资源级规则独自存在时直接生效，不凭空造一份服务级默认值：
            // 造默认值会把未配置的阈值变成"看起来配过"，后续排查时分不清是默认还是真配的
            return override;
        }
        return merge(serviceLevel, override);
    }

    /**
     * 资源级规则覆盖服务级规则。
     *
     * 20261007-chenweihua：fe_rsv_service_rule 的 30 个业务列全部 NOT NULL，
     * 意味着资源级规则一旦存在就是一份<b>完整</b>配置，不存在"只改一个字段"的中间态。
     * 因此这里不做逐字段回落，只补一个可空列——
     * reminder_config（提醒配置 jsonb）。未配提醒的资源级规则应继承服务级的，
     * 否则每建一条资源级规则都要把提醒配置重抄一遍。
     */
    private FeRsvServiceRule merge(FeRsvServiceRule serviceLevel, FeRsvServiceRule resourceLevel) {
        FeRsvServiceRule target = copyOf(resourceLevel);
        if (target.getReminderConfig() == null || target.getReminderConfig().isBlank()) {
            target.setReminderConfig(serviceLevel.getReminderConfig());
        }
        return target;
    }

    /**
     * 逐字段复制服务规则。
     * 20261007-chenweihua：不用 BeanUtils.copyProperties 是因为它连 null 一起复制，
     * 源对象里每个未显式赋值的 Integer 字段都会变成 null 覆盖掉目标对象——
     * 用在这里会把一条完整的资源级规则清空成只剩主键。
     */
    private FeRsvServiceRule copyOf(FeRsvServiceRule src) {
        FeRsvServiceRule target = new FeRsvServiceRule();
        target.setId(src.getId());
        target.setServiceId(src.getServiceId());
        target.setResourceId(src.getResourceId());
        target.setLeadTimeMin(src.getLeadTimeMin());
        target.setBookWindowDays(src.getBookWindowDays());
        target.setCancelBeforeMinutes(src.getCancelBeforeMinutes());
        target.setAllowCancelAfterStart(src.getAllowCancelAfterStart());
        target.setAllowReschedule(src.getAllowReschedule());
        target.setRescheduleFields(src.getRescheduleFields());
        target.setRescheduleDeadlineMin(src.getRescheduleDeadlineMin());
        target.setRescheduleLimit(src.getRescheduleLimit());
        target.setRepeatLimitType(src.getRepeatLimitType());
        target.setMaxPerUserDay(src.getMaxPerUserDay());
        target.setMaxPerUserWeek(src.getMaxPerUserWeek());
        target.setMaxPendingPerUser(src.getMaxPendingPerUser());
        target.setQuantityMax(src.getQuantityMax());
        target.setWaitlistEnabled(src.getWaitlistEnabled());
        target.setWaitlistConfirmMin(src.getWaitlistConfirmMin());
        target.setOverbookCount(src.getOverbookCount());
        target.setHoldMinutes(src.getHoldMinutes());
        target.setCheckinEnabled(src.getCheckinEnabled());
        target.setCheckinMode(src.getCheckinMode());
        target.setCheckinBeforeMin(src.getCheckinBeforeMin());
        target.setCheckinAfterMin(src.getCheckinAfterMin());
        target.setNoshowLimit(src.getNoshowLimit());
        target.setNoshowPeriodDays(src.getNoshowPeriodDays());
        target.setBlacklistDays(src.getBlacklistDays());
        target.setIsBlacklistEnabled(src.getIsBlacklistEnabled());
        target.setPassedPolicy(src.getPassedPolicy());
        target.setGenAheadDays(src.getGenAheadDays());
        target.setReminderConfig(src.getReminderConfig());
        target.setDelFlag(src.getDelFlag());
        target.setCreateBy(src.getCreateBy());
        target.setCreateTime(src.getCreateTime());
        target.setUpdateBy(src.getUpdateBy());
        target.setUpdateTime(src.getUpdateTime());
        return target;
    }

    @Override
    public FeRsvServiceRule selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvServiceRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceRulePO::getId, id)
                .eq(FeRsvServiceRulePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvServiceRuleConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int insert(FeRsvServiceRule rule) {
        return mapper.insert(FeRsvServiceRuleConverter.toPO(rule));
    }

    @Override
    public int update(FeRsvServiceRule rule) {
        return mapper.updateById(FeRsvServiceRuleConverter.toPO(rule));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvServiceRulePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvServiceRulePO::getId, id)
                .eq(FeRsvServiceRulePO::getDelFlag, NOT_DELETED)
                .set(FeRsvServiceRulePO::getDelFlag, DELETED)
                .set(FeRsvServiceRulePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvServiceRuleConverter.toPO(null), wrapper);
    }

    @Override
    public boolean existsByServiceId(Long serviceId) {
        if (serviceId == null) {
            return false;
        }
        LambdaQueryWrapper<FeRsvServiceRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeRsvServiceRulePO::getId)
                .eq(FeRsvServiceRulePO::getServiceId, serviceId)
                .eq(FeRsvServiceRulePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }
}
