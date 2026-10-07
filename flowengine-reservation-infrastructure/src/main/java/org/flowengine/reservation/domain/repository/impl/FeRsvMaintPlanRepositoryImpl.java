package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvMaintPlan;
import org.flowengine.reservation.domain.repository.FeRsvMaintPlanRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvMaintPlanMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 巡检 / 预防性维护计划仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvMaintPlanRepositoryImpl implements FeRsvMaintPlanRepository {

    private final FeRsvMaintPlanMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    /** 启用 */
    private static final String STATUS_ENABLED = "0";

    @Override
    public FeRsvMaintPlan selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvMaintPlan> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvMaintPlan::getId, id)
                .eq(FeRsvMaintPlan::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvMaintPlan> listDuePlans(LocalDateTime dueBefore, int limit) {
        if (dueBefore == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvMaintPlan> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvMaintPlan::getDelFlag, NOT_DELETED)
                .eq(FeRsvMaintPlan::getStatus, STATUS_ENABLED)
                // 下次生成时间为空表示还没排过期的新计划，本轮就该生成
                .and(w -> w.isNull(FeRsvMaintPlan::getNextGenerateTime)
                        .or().le(FeRsvMaintPlan::getNextGenerateTime, dueBefore))
                .orderByAsc(FeRsvMaintPlan::getNextGenerateTime)
                // 限条数：定时任务每轮只处理一批，避免一次生成上万张工单把库压垮
                .last("LIMIT " + normalizeLimit(limit));
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvMaintPlan> listByServiceId(Long serviceId) {
        LambdaQueryWrapper<FeRsvMaintPlan> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvMaintPlan::getDelFlag, NOT_DELETED)
                .eq(serviceId != null, FeRsvMaintPlan::getServiceId, serviceId)
                .orderByDesc(FeRsvMaintPlan::getCreateTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public Long insert(FeRsvMaintPlan plan) {
        mapper.insert(plan);
        return plan.getId();
    }

    @Override
    public int update(FeRsvMaintPlan plan) {
        return mapper.updateById(plan);
    }

    @Override
    public int advanceNextGenerateTime(Long id, LocalDateTime expect, LocalDateTime next) {
        if (id == null || next == null) {
            return 0;
        }
        return mapper.advanceNextGenerateTime(id, expect, next);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvMaintPlan> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvMaintPlan::getId, id)
                .eq(FeRsvMaintPlan::getDelFlag, NOT_DELETED)
                .set(FeRsvMaintPlan::getDelFlag, DELETED)
                .set(FeRsvMaintPlan::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private static int normalizeLimit(int limit) {
        if (limit <= 0) {
            return 100;
        }
        return Math.min(limit, 1000);
    }
}