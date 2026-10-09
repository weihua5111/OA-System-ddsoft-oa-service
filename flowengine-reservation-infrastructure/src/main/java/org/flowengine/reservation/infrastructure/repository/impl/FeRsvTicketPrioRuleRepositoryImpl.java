package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvTicketPrioRule;
import org.flowengine.reservation.domain.repository.FeRsvTicketPrioRuleRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvTicketPrioRuleMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.FeRsvTicketPrioRulePO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvTicketPrioRuleConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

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
        LambdaQueryWrapper<FeRsvTicketPrioRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvTicketPrioRulePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvTicketPrioRulePO::getEnabled, ENABLED)
                // 服务级与全局规则都要：判定要跨两者比对 target_prio 取最小，
                // 只按服务过滤会让全局规则形同虚设
                .and(serviceId != null, w -> w.eq(FeRsvTicketPrioRulePO::getServiceId, serviceId)
                        .or().isNull(FeRsvTicketPrioRulePO::getServiceId))
                // sort 先、主键后：只按 sort 排时相同 sort 的顺序由存储顺序决定，
                // 两次判定可能得到不同结果，进而在日志里出现「同样条件判出不同命中顺序」
                .orderByAsc(FeRsvTicketPrioRulePO::getSort)
                .orderByAsc(FeRsvTicketPrioRulePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvTicketPrioRuleConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvTicketPrioRule> listByServiceId(Long serviceId) {
        LambdaQueryWrapper<FeRsvTicketPrioRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvTicketPrioRulePO::getDelFlag, NOT_DELETED)
                .and(serviceId != null, w -> w.eq(FeRsvTicketPrioRulePO::getServiceId, serviceId)
                        .or().isNull(FeRsvTicketPrioRulePO::getServiceId))
                .orderByAsc(FeRsvTicketPrioRulePO::getSort);
        return mapper.selectList(wrapper).stream().map(FeRsvTicketPrioRuleConverter::toDomain).toList();
    }

    @Override
    public FeRsvTicketPrioRule selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvTicketPrioRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvTicketPrioRulePO::getId, id)
                .eq(FeRsvTicketPrioRulePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvTicketPrioRuleConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FeRsvTicketPrioRule rule) {
        FeRsvTicketPrioRulePO _po = FeRsvTicketPrioRuleConverter.toPO(rule);
        mapper.insert(_po);
        rule.setId(_po.getId());
        return rule.getId();
    }

    @Override
    public int update(FeRsvTicketPrioRule rule) {
        return mapper.updateById(FeRsvTicketPrioRuleConverter.toPO(rule));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvTicketPrioRulePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvTicketPrioRulePO::getId, id)
                .eq(FeRsvTicketPrioRulePO::getDelFlag, NOT_DELETED)
                .set(FeRsvTicketPrioRulePO::getDelFlag, DELETED)
                .set(FeRsvTicketPrioRulePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvTicketPrioRuleConverter.toPO(null), wrapper);
    }

    @Override
    public PageResult<FeRsvTicketPrioRule> selectPage(int pageNum, int pageSize, Long serviceId, String keyword) {
        LambdaQueryWrapper<FeRsvTicketPrioRulePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvTicketPrioRulePO::getDelFlag, NOT_DELETED)
                .and(serviceId != null, w -> w.eq(FeRsvTicketPrioRulePO::getServiceId, serviceId)
                        .or().isNull(FeRsvTicketPrioRulePO::getServiceId))
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvTicketPrioRulePO::getName, keyword)
                        .or().like(FeRsvTicketPrioRulePO::getTargetPrio, keyword))
                .orderByAsc(FeRsvTicketPrioRulePO::getSort)
                .orderByAsc(FeRsvTicketPrioRulePO::getId);
        Page<FeRsvTicketPrioRulePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvTicketPrioRuleConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }
}
