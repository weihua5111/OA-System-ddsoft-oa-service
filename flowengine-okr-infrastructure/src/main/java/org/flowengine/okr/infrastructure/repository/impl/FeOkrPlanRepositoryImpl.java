package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.okr.domain.entity.FeOkrPlan;
import org.flowengine.okr.domain.repository.FeOkrPlanRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrPlanMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrPlanPO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrPlanConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * OKR 计划仓储实现。
 * 开发时间：2026-11-10 作者：chenweihua
 *
 * <p>删除走逻辑删（del_flag），与 fe_okr_task_link 一致；所有查询都带 del_flag='0'，
 * 与库上四条部分索引的谓词对齐，保证走索引而不是全表扫。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrPlanRepositoryImpl implements FeOkrPlanRepository {

    private final FeOkrPlanMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public Long save(FeOkrPlan plan) {
        FeOkrPlanPO po = FeOkrPlanConverter.toPO(plan);
        mapper.insert(po);
        plan.setId(po.getId());
        return po.getId();
    }

    @Override
    public int update(FeOkrPlan plan) {
        return mapper.updateById(FeOkrPlanConverter.toPO(plan));
    }

    @Override
    public FeOkrPlan findById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrPlanPO::getId, id)
                .eq(FeOkrPlanPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrPlanConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrPlan> listByKrId(Long krId) {
        if (krId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrPlanPO::getKrId, krId)
                .eq(FeOkrPlanPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeOkrPlanPO::getSortOrder)
                .orderByAsc(FeOkrPlanPO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrPlanConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrPlan> listByKrIds(Collection<Long> krIds) {
        if (krIds == null || krIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeOkrPlanPO::getKrId, krIds)
                .eq(FeOkrPlanPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeOkrPlanPO::getSortOrder)
                .orderByAsc(FeOkrPlanPO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrPlanConverter::toDomain).toList();
    }

    @Override
    public int removeById(Long id) {
        if (id == null) {
            return 0;
        }
        LambdaUpdateWrapper<FeOkrPlanPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrPlanPO::getId, id)
                .eq(FeOkrPlanPO::getDelFlag, NOT_DELETED)
                .set(FeOkrPlanPO::getDelFlag, DELETED)
                .set(FeOkrPlanPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int countByKrId(Long krId) {
        if (krId == null) {
            return 0;
        }
        LambdaQueryWrapper<FeOkrPlanPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrPlanPO::getKrId, krId)
                .eq(FeOkrPlanPO::getDelFlag, NOT_DELETED);
        return Math.toIntExact(mapper.selectCount(wrapper));
    }
}
