package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmDailySnapshotMapper;
import org.flowengine.infrastructure.pm.persistence.PmDailySnapshotPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmDailySnapshotConverter;
import org.flowengine.pm.domain.model.entity.PmDailySnapshot;
import org.flowengine.pm.domain.repository.PmDailySnapshotRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

/** pm_daily_snapshot 仓储实现（：照 avue 模板。M4 pm P2：Mapper 挂钩 PO，域实体经转换器出入；实体无 delFlag，del_flag 口径与纯化前一致＝不追加）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmDailySnapshotRepositoryImpl implements PmDailySnapshotRepository {

    private final PmDailySnapshotMapper mapper;

    @Override
    public PmDailySnapshot selectById(Long id) {
        LambdaQueryWrapper<PmDailySnapshotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDailySnapshotPO::getId, id);
        return PmDailySnapshotConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmDailySnapshot> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmDailySnapshotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmDailySnapshotPO::getId, ids);
        return PmDailySnapshotConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmDailySnapshot> selectProjectTrend(Long projectId, LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmDailySnapshotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDailySnapshotPO::getProjectId, projectId).eq(PmDailySnapshotPO::getIterationId, 0L);
        wrapper.ge(from != null, PmDailySnapshotPO::getSnapshotDate, from);
        wrapper.le(to != null, PmDailySnapshotPO::getSnapshotDate, to);
        wrapper.orderByAsc(PmDailySnapshotPO::getSnapshotDate);
        return PmDailySnapshotConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmDailySnapshot> selectProjectTrendStrictRange(Long projectId, LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmDailySnapshotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDailySnapshotPO::getProjectId, projectId).eq(PmDailySnapshotPO::getIterationId, 0L);
        wrapper.ge(PmDailySnapshotPO::getSnapshotDate, from).le(PmDailySnapshotPO::getSnapshotDate, to);
        wrapper.orderByAsc(PmDailySnapshotPO::getSnapshotDate);
        return PmDailySnapshotConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmDailySnapshot> selectBurnColumnsByIterationId(Long iterationId) {
        LambdaQueryWrapper<PmDailySnapshotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmDailySnapshotPO::getSnapshotDate, PmDailySnapshotPO::getRemainingHours,
                PmDailySnapshotPO::getRemainingPoints);
        wrapper.eq(PmDailySnapshotPO::getIterationId, iterationId);
        wrapper.orderByAsc(PmDailySnapshotPO::getSnapshotDate);
        return PmDailySnapshotConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public long countByProjectIdAndSnapshotDateAndIterationId(Long projectId, LocalDate snapshotDate, Long iterationId) {
        LambdaQueryWrapper<PmDailySnapshotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDailySnapshotPO::getProjectId, projectId)
               .eq(PmDailySnapshotPO::getSnapshotDate, snapshotDate)
               .eq(PmDailySnapshotPO::getIterationId, iterationId);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmDailySnapshot entity) {
        PmDailySnapshotPO po = PmDailySnapshotConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmDailySnapshot patch) {
        LambdaUpdateWrapper<PmDailySnapshotPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmDailySnapshotPO::getId, patch.getId());
        wrapper
               .set(patch.getProjectId() != null, PmDailySnapshotPO::getProjectId, patch.getProjectId())
               .set(patch.getSnapshotDate() != null, PmDailySnapshotPO::getSnapshotDate, patch.getSnapshotDate())
               .set(patch.getIterationId() != null, PmDailySnapshotPO::getIterationId, patch.getIterationId())
               .set(patch.getRemainingHours() != null, PmDailySnapshotPO::getRemainingHours, patch.getRemainingHours())
               .set(patch.getTotalHours() != null, PmDailySnapshotPO::getTotalHours, patch.getTotalHours())
               .set(patch.getRemainingPoints() != null, PmDailySnapshotPO::getRemainingPoints, patch.getRemainingPoints())
               .set(patch.getTotalPoints() != null, PmDailySnapshotPO::getTotalPoints, patch.getTotalPoints())
               .set(patch.getStatusCountsJson() != null, PmDailySnapshotPO::getStatusCountsJson, patch.getStatusCountsJson())
               .set(patch.getPv() != null, PmDailySnapshotPO::getPv, patch.getPv())
               .set(patch.getEv() != null, PmDailySnapshotPO::getEv, patch.getEv())
               .set(patch.getAc() != null, PmDailySnapshotPO::getAc, patch.getAc())
               .set(patch.getProgress() != null, PmDailySnapshotPO::getProgress, patch.getProgress())
               .set(patch.getHealth() != null, PmDailySnapshotPO::getHealth, patch.getHealth())
               .set(PmDailySnapshotPO::getUpdateBy, patch.getUpdateBy())
               .set(PmDailySnapshotPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmDailySnapshot> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmDailySnapshotPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmDailySnapshotPO::getProjectId, projectId);
        return PmDailySnapshotConverter.toDomainList(mapper.selectList(wrapper));
    }
}
