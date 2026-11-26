package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmBaselineItemMapper;
import org.flowengine.pm.domain.model.entity.PmBaselineItem;
import org.flowengine.pm.domain.repository.PmBaselineItemRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_baseline_item 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmBaselineItemRepositoryImpl implements PmBaselineItemRepository {

    private final PmBaselineItemMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmBaselineItem selectById(Long id) {
        LambdaQueryWrapper<PmBaselineItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBaselineItem::getId, id);
        wrapper.eq(PmBaselineItem::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmBaselineItem> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmBaselineItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmBaselineItem::getId, ids);
        wrapper.eq(PmBaselineItem::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmBaselineItem> selectList(LambdaQueryWrapper<PmBaselineItem> wrapper) {
        wrapper.eq(PmBaselineItem::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmBaselineItem> selectPage(IPage<PmBaselineItem> page, LambdaQueryWrapper<PmBaselineItem> wrapper) {
        wrapper.eq(PmBaselineItem::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmBaselineItem> wrapper) {
        wrapper.eq(PmBaselineItem::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmBaselineItem entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmBaselineItem patch) {
        LambdaUpdateWrapper<PmBaselineItem> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmBaselineItem::getId, patch.getId());
        wrapper.eq(PmBaselineItem::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getBaselineId() != null, PmBaselineItem::getBaselineId, patch.getBaselineId())
               .set(patch.getProjectId() != null, PmBaselineItem::getProjectId, patch.getProjectId())
               .set(patch.getObjectType() != null, PmBaselineItem::getObjectType, patch.getObjectType())
               .set(patch.getObjectId() != null, PmBaselineItem::getObjectId, patch.getObjectId())
               .set(patch.getPlannedStart() != null, PmBaselineItem::getPlannedStart, patch.getPlannedStart())
               .set(patch.getPlannedEnd() != null, PmBaselineItem::getPlannedEnd, patch.getPlannedEnd())
               .set(patch.getDurationDays() != null, PmBaselineItem::getDurationDays, patch.getDurationDays())
               .set(patch.getEstimatedHours() != null, PmBaselineItem::getEstimatedHours, patch.getEstimatedHours())
               .set(PmBaselineItem::getUpdateBy, patch.getUpdateBy())
               .set(PmBaselineItem::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmBaselineItem> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmBaselineItem::getId, ids)
               .eq(PmBaselineItem::getDelFlag, NOT_DELETED)
               .set(PmBaselineItem::getDelFlag, DELETED)
               .set(PmBaselineItem::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmBaselineItem> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmBaselineItem> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBaselineItem::getProjectId, projectId);
        wrapper.eq(PmBaselineItem::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
