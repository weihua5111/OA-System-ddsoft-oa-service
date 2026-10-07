package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvSlaPolicy;
import org.flowengine.reservation.domain.repository.FeRsvSlaPolicyRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvSlaPolicyMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * SLA 策略仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvSlaPolicyRepositoryImpl implements FeRsvSlaPolicyRepository {

    private final FeRsvSlaPolicyMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    /**启用状态 */
    private static final String STATUS_ENABLED = "0";

    /**
     * {@inheritDoc}
     *
     * <p>四次查询按「具体 → 宽泛」逐级降级，任何一级命中即返回。
     * 逐级查询而非一次拉全部后在内存里挑，是因为调用方在工单受理链路上，
     * 每张工单都会走一次；四次带索引的精确查询比拉回一堆策略再排序更省。
     */
    @Override
    public FeRsvSlaPolicy resolveEffective(Long serviceId, String priority) {
        if (serviceId != null) {
            FeRsvSlaPolicy hit = findEnabled(serviceId, priority, true);
            if (hit != null) {
                return hit;
            }
            // 服务级不限优先级：对该服务全部优先级兜底
            hit = findEnabled(serviceId, null, true);
            if (hit != null) {
                return hit;
            }
        }
        // 全局级：服务没配策略时用平台默认
        FeRsvSlaPolicy hit = findEnabled(null, priority, false);
        return hit != null ? hit : findEnabled(null, null, false);
    }

    /**
     * 按服务与优先级找一条启用中的策略。
     *
     * @param serviceId        服务 ID
     * @param priority         优先级，为空表示不限优先级
     * @param requireServiceLevel true=要求 service_id 等于入参；false=要求 service_id 为空（全局）
     * @return 策略，不存在返回 null
     */
    private FeRsvSlaPolicy findEnabled(Long serviceId, String priority, boolean requireServiceLevel) {
        LambdaQueryWrapper<FeRsvSlaPolicy> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlaPolicy::getDelFlag, NOT_DELETED)
                .eq(FeRsvSlaPolicy::getStatus, STATUS_ENABLED);
        if (requireServiceLevel) {
            wrapper.eq(FeRsvSlaPolicy::getServiceId, serviceId);
        } else {
            wrapper.isNull(FeRsvSlaPolicy::getServiceId);
        }
        if (StringUtils.isNotBlank(priority)) {
            wrapper.eq(FeRsvSlaPolicy::getPriority, priority);
        } else {
            // 入参没给优先级时只接受不限优先级的策略：
            // 拿一条「仅对 P1 生效」的策略去管 P2 工单是错的
            wrapper.isNull(FeRsvSlaPolicy::getPriority);
        }
        // 限定一条：同条件配了多条时取最早创建的那条。
        // 不加这个限制会让多条配置随机命中，用户看到的时限每次刷新都可能变
        wrapper.orderByAsc(FeRsvSlaPolicy::getCreateTime)
                .orderByAsc(FeRsvSlaPolicy::getId)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public FeRsvSlaPolicy selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvSlaPolicy> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlaPolicy::getId, id)
                .eq(FeRsvSlaPolicy::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvSlaPolicy> listByServiceId(Long serviceId) {
        LambdaQueryWrapper<FeRsvSlaPolicy> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlaPolicy::getDelFlag, NOT_DELETED)
                .and(serviceId != null, w -> w.eq(FeRsvSlaPolicy::getServiceId, serviceId)
                        .or().isNull(FeRsvSlaPolicy::getServiceId))
                .orderByDesc(FeRsvSlaPolicy::getServiceId)
                .orderByAsc(FeRsvSlaPolicy::getPriority);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<FeRsvSlaPolicy> selectPage(IPage<FeRsvSlaPolicy> page, Long serviceId,
                                             String status, String keyword) {
        LambdaQueryWrapper<FeRsvSlaPolicy> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlaPolicy::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(status), FeRsvSlaPolicy::getStatus, status)
                .eq(serviceId != null, FeRsvSlaPolicy::getServiceId, serviceId)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvSlaPolicy::getName, keyword)
                        .or().like(FeRsvSlaPolicy::getCode, keyword))
                .orderByDesc(FeRsvSlaPolicy::getCreateTime);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public Long insert(FeRsvSlaPolicy policy) {
        mapper.insert(policy);
        return policy.getId();
    }

    @Override
    public int update(FeRsvSlaPolicy policy) {
        return mapper.updateById(policy);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvSlaPolicy> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvSlaPolicy::getId, id)
                .eq(FeRsvSlaPolicy::getDelFlag, NOT_DELETED)
                .set(FeRsvSlaPolicy::getDelFlag, DELETED)
                .set(FeRsvSlaPolicy::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        if (StringUtils.isBlank(code)) {
            return false;
        }
        LambdaQueryWrapper<FeRsvSlaPolicy> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlaPolicy::getCode, code)
                .eq(FeRsvSlaPolicy::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FeRsvSlaPolicy::getId, excludeId);
        return mapper.selectCount(wrapper) > 0;
    }
}