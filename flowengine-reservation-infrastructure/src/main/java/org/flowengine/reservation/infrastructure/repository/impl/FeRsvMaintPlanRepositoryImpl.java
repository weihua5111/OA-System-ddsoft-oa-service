package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvMaintPlan;
import org.flowengine.reservation.domain.repository.FeRsvMaintPlanRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvMaintPlanMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.FeRsvMaintPlanPO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvMaintPlanConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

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
        LambdaQueryWrapper<FeRsvMaintPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvMaintPlanPO::getId, id)
                .eq(FeRsvMaintPlanPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvMaintPlanConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvMaintPlan> listDuePlans(LocalDateTime dueBefore, int limit) {
        if (dueBefore == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvMaintPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvMaintPlanPO::getDelFlag, NOT_DELETED)
                .eq(FeRsvMaintPlanPO::getStatus, STATUS_ENABLED)
                // 下次生成时间为空表示还没排过期的新计划，本轮就该生成
                .and(w -> w.isNull(FeRsvMaintPlanPO::getNextGenerateTime)
                        .or().le(FeRsvMaintPlanPO::getNextGenerateTime, dueBefore))
                .orderByAsc(FeRsvMaintPlanPO::getNextGenerateTime)
                // 限条数：定时任务每轮只处理一批，避免一次生成上万张工单把库压垮
                .last("LIMIT " + normalizeLimit(limit));
        return mapper.selectList(wrapper).stream().map(FeRsvMaintPlanConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvMaintPlan> listByServiceId(Long serviceId) {
        LambdaQueryWrapper<FeRsvMaintPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvMaintPlanPO::getDelFlag, NOT_DELETED)
                .eq(serviceId != null, FeRsvMaintPlanPO::getServiceId, serviceId)
                .orderByDesc(FeRsvMaintPlanPO::getCreateTime);
        return mapper.selectList(wrapper).stream().map(FeRsvMaintPlanConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeRsvMaintPlan plan) {
        FeRsvMaintPlanPO _po = FeRsvMaintPlanConverter.toPO(plan);
        mapper.insert(_po);
        plan.setId(_po.getId());
        return plan.getId();
    }

    @Override
    public int update(FeRsvMaintPlan plan) {
        return mapper.updateById(FeRsvMaintPlanConverter.toPO(plan));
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
        LambdaUpdateWrapper<FeRsvMaintPlanPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvMaintPlanPO::getId, id)
                .eq(FeRsvMaintPlanPO::getDelFlag, NOT_DELETED)
                .set(FeRsvMaintPlanPO::getDelFlag, DELETED)
                .set(FeRsvMaintPlanPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvMaintPlanConverter.toPO(null), wrapper);
    }

    private static int normalizeLimit(int limit) {
        if (limit <= 0) {
            return 100;
        }
        return Math.min(limit, 1000);
    }

    @Override
    public PageResult<FeRsvMaintPlan> selectPage(int pageNum, int pageSize, String status, String keyword) {
        LambdaQueryWrapper<FeRsvMaintPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvMaintPlanPO::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(status), FeRsvMaintPlanPO::getStatus, status)
                // 20261007-chenweihua：关键字同时匹配 code 与 name——运营按编码找计划、
                // 按名称找计划都是常态；code 列已由迁移 V20261007_01 补齐。
                .and(StringUtils.isNotBlank(keyword), w -> w
                        .like(FeRsvMaintPlanPO::getCode, keyword)
                        .or()
                        .like(FeRsvMaintPlanPO::getName, keyword))
                .orderByDesc(FeRsvMaintPlanPO::getCreateTime);
        Page<FeRsvMaintPlanPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvMaintPlanConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }
}
