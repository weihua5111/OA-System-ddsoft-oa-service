package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvSlaPolicy;
import org.flowengine.reservation.domain.repository.FeRsvSlaPolicyRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvSlaPolicyMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.FeRsvSlaPolicyPO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvSlaPolicyConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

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
        LambdaQueryWrapper<FeRsvSlaPolicyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlaPolicyPO::getDelFlag, NOT_DELETED)
                .eq(FeRsvSlaPolicyPO::getStatus, STATUS_ENABLED);
        if (requireServiceLevel) {
            wrapper.eq(FeRsvSlaPolicyPO::getServiceId, serviceId);
        } else {
            wrapper.isNull(FeRsvSlaPolicyPO::getServiceId);
        }
        if (StringUtils.isNotBlank(priority)) {
            wrapper.eq(FeRsvSlaPolicyPO::getPriority, priority);
        } else {
            // 入参没给优先级时只接受不限优先级的策略：
            // 拿一条「仅对 P1 生效」的策略去管 P2 工单是错的
            wrapper.isNull(FeRsvSlaPolicyPO::getPriority);
        }
        // 限定一条：同条件配了多条时取最早创建的那条。
        // 不加这个限制会让多条配置随机命中，用户看到的时限每次刷新都可能变
        wrapper.orderByAsc(FeRsvSlaPolicyPO::getCreateTime)
                .orderByAsc(FeRsvSlaPolicyPO::getId)
                .last("LIMIT 1");
        return FeRsvSlaPolicyConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeRsvSlaPolicy selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvSlaPolicyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlaPolicyPO::getId, id)
                .eq(FeRsvSlaPolicyPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvSlaPolicyConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvSlaPolicy> listByServiceId(Long serviceId) {
        LambdaQueryWrapper<FeRsvSlaPolicyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlaPolicyPO::getDelFlag, NOT_DELETED)
                .and(serviceId != null, w -> w.eq(FeRsvSlaPolicyPO::getServiceId, serviceId)
                        .or().isNull(FeRsvSlaPolicyPO::getServiceId))
                .orderByDesc(FeRsvSlaPolicyPO::getServiceId)
                .orderByAsc(FeRsvSlaPolicyPO::getPriority);
        return mapper.selectList(wrapper).stream().map(FeRsvSlaPolicyConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeRsvSlaPolicy> selectPage(int pageNum, int pageSize, Long serviceId,
                                             String status, String keyword) {
        LambdaQueryWrapper<FeRsvSlaPolicyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlaPolicyPO::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(status), FeRsvSlaPolicyPO::getStatus, status)
                .eq(serviceId != null, FeRsvSlaPolicyPO::getServiceId, serviceId)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvSlaPolicyPO::getName, keyword)
                        .or().like(FeRsvSlaPolicyPO::getCode, keyword))
                .orderByDesc(FeRsvSlaPolicyPO::getCreateTime);
        Page<FeRsvSlaPolicyPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvSlaPolicyConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FeRsvSlaPolicy policy) {
        FeRsvSlaPolicyPO _po = FeRsvSlaPolicyConverter.toPO(policy);
        mapper.insert(_po);
        policy.setId(_po.getId());
        return policy.getId();
    }

    @Override
    public int update(FeRsvSlaPolicy policy) {
        return mapper.updateById(FeRsvSlaPolicyConverter.toPO(policy));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvSlaPolicyPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvSlaPolicyPO::getId, id)
                .eq(FeRsvSlaPolicyPO::getDelFlag, NOT_DELETED)
                .set(FeRsvSlaPolicyPO::getDelFlag, DELETED)
                .set(FeRsvSlaPolicyPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvSlaPolicyConverter.toPO(null), wrapper);
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        if (StringUtils.isBlank(code)) {
            return false;
        }
        LambdaQueryWrapper<FeRsvSlaPolicyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvSlaPolicyPO::getCode, code)
                .eq(FeRsvSlaPolicyPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FeRsvSlaPolicyPO::getId, excludeId);
        return mapper.selectCount(wrapper) > 0;
    }
}
