package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.stream.Collectors;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmBaselineItemMapper;
import org.flowengine.pm.domain.model.entity.PmBaselineItem;
import org.flowengine.infrastructure.pm.persistence.PmBaselineItemPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmBaselineItemConverter;
import org.flowengine.pm.domain.repository.PmBaselineItemRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_baseline_item 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmBaselineItemRepositoryImpl implements PmBaselineItemRepository {

    private final PmBaselineItemMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmBaselineItem selectById(Long id) {
        LambdaQueryWrapper<PmBaselineItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBaselineItemPO::getId, id);
        wrapper.eq(PmBaselineItemPO::getDelFlag, NOT_DELETED);
        return PmBaselineItemConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmBaselineItem> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmBaselineItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmBaselineItemPO::getId, ids);
        wrapper.eq(PmBaselineItemPO::getDelFlag, NOT_DELETED);
        return PmBaselineItemConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmBaselineItem> selectByBaselineId(Long baselineId) {
        LambdaQueryWrapper<PmBaselineItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBaselineItemPO::getBaselineId, baselineId);
        wrapper.eq(PmBaselineItemPO::getDelFlag, NOT_DELETED);
        return PmBaselineItemConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<Long> selectIdsByBaselineIds(List<Long> baselineIds) {
        if (baselineIds == null || baselineIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmBaselineItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmBaselineItemPO::getId);
        wrapper.in(PmBaselineItemPO::getBaselineId, baselineIds);
        wrapper.eq(PmBaselineItemPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(PmBaselineItemPO::getId).collect(Collectors.toList());
    }

    @Override
    public List<PmBaselineItem> selectTaskSnapshotsByBaselineId(Long baselineId) {
        LambdaQueryWrapper<PmBaselineItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmBaselineItemPO::getObjectId, PmBaselineItemPO::getPlannedStart, PmBaselineItemPO::getPlannedEnd);
        wrapper.eq(PmBaselineItemPO::getBaselineId, baselineId);
        wrapper.eq(PmBaselineItemPO::getObjectType, "task");
        wrapper.eq(PmBaselineItemPO::getDelFlag, NOT_DELETED);
        return PmBaselineItemConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmBaselineItem entity) {
        PmBaselineItemPO po = PmBaselineItemConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmBaselineItem patch) {
        LambdaUpdateWrapper<PmBaselineItemPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmBaselineItemPO::getId, patch.getId());
        wrapper.eq(PmBaselineItemPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getBaselineId() != null, PmBaselineItemPO::getBaselineId, patch.getBaselineId())
               .set(patch.getProjectId() != null, PmBaselineItemPO::getProjectId, patch.getProjectId())
               .set(patch.getObjectType() != null, PmBaselineItemPO::getObjectType, patch.getObjectType())
               .set(patch.getObjectId() != null, PmBaselineItemPO::getObjectId, patch.getObjectId())
               .set(patch.getPlannedStart() != null, PmBaselineItemPO::getPlannedStart, patch.getPlannedStart())
               .set(patch.getPlannedEnd() != null, PmBaselineItemPO::getPlannedEnd, patch.getPlannedEnd())
               .set(patch.getDurationDays() != null, PmBaselineItemPO::getDurationDays, patch.getDurationDays())
               .set(patch.getEstimatedHours() != null, PmBaselineItemPO::getEstimatedHours, patch.getEstimatedHours())
               .set(PmBaselineItemPO::getUpdateBy, patch.getUpdateBy())
               .set(PmBaselineItemPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmBaselineItemPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmBaselineItemPO::getId, ids)
               .eq(PmBaselineItemPO::getDelFlag, NOT_DELETED)
               .set(PmBaselineItemPO::getDelFlag, DELETED)
               .set(PmBaselineItemPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmBaselineItem> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmBaselineItemPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBaselineItemPO::getProjectId, projectId);
        wrapper.eq(PmBaselineItemPO::getDelFlag, NOT_DELETED);
        return PmBaselineItemConverter.toDomainList(mapper.selectList(wrapper));
    }
}
