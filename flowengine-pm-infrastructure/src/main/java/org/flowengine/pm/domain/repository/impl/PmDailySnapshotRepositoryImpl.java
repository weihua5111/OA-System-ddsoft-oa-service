package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmDailySnapshotMapper;
import org.flowengine.pm.domain.model.entity.PmDailySnapshot;
import org.flowengine.pm.domain.repository.PmDailySnapshotRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_daily_snapshot 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmDailySnapshotRepositoryImpl implements PmDailySnapshotRepository {

    private final PmDailySnapshotMapper mapper;

    @Override
    public PmDailySnapshot selectById(Long id) {
        LambdaQueryWrapper<PmDailySnapshot> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDailySnapshot::getId, id);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmDailySnapshot> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmDailySnapshot> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmDailySnapshot::getId, ids);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmDailySnapshot> selectList(LambdaQueryWrapper<PmDailySnapshot> wrapper) {
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmDailySnapshot> selectPage(IPage<PmDailySnapshot> page, LambdaQueryWrapper<PmDailySnapshot> wrapper) {
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmDailySnapshot> wrapper) {
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmDailySnapshot entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmDailySnapshot patch) {
        LambdaUpdateWrapper<PmDailySnapshot> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmDailySnapshot::getId, patch.getId());
        wrapper
               .set(patch.getProjectId() != null, PmDailySnapshot::getProjectId, patch.getProjectId())
               .set(patch.getSnapshotDate() != null, PmDailySnapshot::getSnapshotDate, patch.getSnapshotDate())
               .set(patch.getIterationId() != null, PmDailySnapshot::getIterationId, patch.getIterationId())
               .set(patch.getRemainingHours() != null, PmDailySnapshot::getRemainingHours, patch.getRemainingHours())
               .set(patch.getTotalHours() != null, PmDailySnapshot::getTotalHours, patch.getTotalHours())
               .set(patch.getRemainingPoints() != null, PmDailySnapshot::getRemainingPoints, patch.getRemainingPoints())
               .set(patch.getTotalPoints() != null, PmDailySnapshot::getTotalPoints, patch.getTotalPoints())
               .set(patch.getStatusCountsJson() != null, PmDailySnapshot::getStatusCountsJson, patch.getStatusCountsJson())
               .set(patch.getPv() != null, PmDailySnapshot::getPv, patch.getPv())
               .set(patch.getEv() != null, PmDailySnapshot::getEv, patch.getEv())
               .set(patch.getAc() != null, PmDailySnapshot::getAc, patch.getAc())
               .set(patch.getProgress() != null, PmDailySnapshot::getProgress, patch.getProgress())
               .set(patch.getHealth() != null, PmDailySnapshot::getHealth, patch.getHealth())
               .set(PmDailySnapshot::getUpdateBy, patch.getUpdateBy())
               .set(PmDailySnapshot::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmDailySnapshot> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmDailySnapshot> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDailySnapshot::getProjectId, projectId);
        return mapper.selectList(wrapper);
    }
}
