package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvTicketPrioRule;
import org.flowengine.reservation.domain.repository.FeRsvTicketPrioRuleRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvTicketPrioRuleMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工单优先级判定规则仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvTicketPrioRuleRepositoryImpl implements FeRsvTicketPrioRuleRepository {

    private final FeRsvTicketPrioRuleMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    /** 启用 */
    private static final String ENABLED = "0";

    @Override
    public List<FeRsvTicketPrioRule> listEnabledForJudge(Long serviceId) {
        LambdaQueryWrapper<FeRsvTicketPrioRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvTicketPrioRule::getDelFlag, NOT_DELETED)
                .eq(FeRsvTicketPrioRule::getEnabled, ENABLED)
                // 服务级与全局规则都要：判定要跨两者比对 target_prio 取最小，
                // 只按服务过滤会让全局规则形同虚设
                .and(serviceId != null, w -> w.eq(FeRsvTicketPrioRule::getServiceId, serviceId)
                        .or().isNull(FeRsvTicketPrioRule::getServiceId))
                // sort 先、主键后：只按 sort 排时相同 sort 的顺序由存储顺序决定，
                // 两次判定可能得到不同结果，进而在日志里出现「同样条件判出不同命中顺序」
                .orderByAsc(FeRsvTicketPrioRule::getSort)
                .orderByAsc(FeRsvTicketPrioRule::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvTicketPrioRule> listByServiceId(Long serviceId) {
        LambdaQueryWrapper<FeRsvTicketPrioRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvTicketPrioRule::getDelFlag, NOT_DELETED)
                .and(serviceId != null, w -> w.eq(FeRsvTicketPrioRule::getServiceId, serviceId)
                        .or().isNull(FeRsvTicketPrioRule::getServiceId))
                .orderByAsc(FeRsvTicketPrioRule::getSort);
        return mapper.selectList(wrapper);
    }

    @Override
    public FeRsvTicketPrioRule selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvTicketPrioRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvTicketPrioRule::getId, id)
                .eq(FeRsvTicketPrioRule::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public Long insert(FeRsvTicketPrioRule rule) {
        mapper.insert(rule);
        return rule.getId();
    }

    @Override
    public int update(FeRsvTicketPrioRule rule) {
        return mapper.updateById(rule);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvTicketPrioRule> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvTicketPrioRule::getId, id)
                .eq(FeRsvTicketPrioRule::getDelFlag, NOT_DELETED)
                .set(FeRsvTicketPrioRule::getDelFlag, DELETED)
                .set(FeRsvTicketPrioRule::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public IPage<FeRsvTicketPrioRule> selectPage(IPage<FeRsvTicketPrioRule> page, Long serviceId, String keyword) {
        LambdaQueryWrapper<FeRsvTicketPrioRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvTicketPrioRule::getDelFlag, NOT_DELETED)
                .and(serviceId != null, w -> w.eq(FeRsvTicketPrioRule::getServiceId, serviceId)
                        .or().isNull(FeRsvTicketPrioRule::getServiceId))
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvTicketPrioRule::getName, keyword)
                        .or().like(FeRsvTicketPrioRule::getTargetPrio, keyword))
                .orderByAsc(FeRsvTicketPrioRule::getSort)
                .orderByAsc(FeRsvTicketPrioRule::getId);
        return mapper.selectPage(page, wrapper);
    }
}