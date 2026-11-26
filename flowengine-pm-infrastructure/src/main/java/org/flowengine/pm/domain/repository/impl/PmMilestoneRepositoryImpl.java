package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmMilestoneMapper;
import org.flowengine.pm.domain.model.entity.PmMilestone;
import org.flowengine.pm.domain.repository.PmMilestoneRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_milestone 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmMilestoneRepositoryImpl implements PmMilestoneRepository {

    private final PmMilestoneMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmMilestone selectById(Long id) {
        LambdaQueryWrapper<PmMilestone> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmMilestone::getId, id);
        wrapper.eq(PmMilestone::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmMilestone> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmMilestone> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmMilestone::getId, ids);
        wrapper.eq(PmMilestone::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmMilestone> selectList(LambdaQueryWrapper<PmMilestone> wrapper) {
        wrapper.eq(PmMilestone::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmMilestone> selectPage(IPage<PmMilestone> page, LambdaQueryWrapper<PmMilestone> wrapper) {
        wrapper.eq(PmMilestone::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmMilestone> wrapper) {
        wrapper.eq(PmMilestone::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmMilestone entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmMilestone patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmMilestone> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmMilestone::getId, patch.getId());
        wrapper.eq(PmMilestone::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmMilestone::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmMilestone::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, PmMilestone::getName, patch.getName())
               .set(patch.getPlannedDate() != null, PmMilestone::getPlannedDate, patch.getPlannedDate())
               .set(patch.getActualDate() != null, PmMilestone::getActualDate, patch.getActualDate())
               .set(patch.getOwnerId() != null, PmMilestone::getOwnerId, patch.getOwnerId())
               .set(patch.getOwnerName() != null, PmMilestone::getOwnerName, patch.getOwnerName())
               .set(patch.getDeliverable() != null, PmMilestone::getDeliverable, patch.getDeliverable())
               .set(patch.getAcceptorId() != null, PmMilestone::getAcceptorId, patch.getAcceptorId())
               .set(patch.getAcceptorName() != null, PmMilestone::getAcceptorName, patch.getAcceptorName())
               .set(patch.getAcceptanceStatus() != null, PmMilestone::getAcceptanceStatus, patch.getAcceptanceStatus())
               .set(patch.getTaskId() != null, PmMilestone::getTaskId, patch.getTaskId())
               .set(patch.getDescription() != null, PmMilestone::getDescription, patch.getDescription())
               .set(PmMilestone::getUpdateBy, patch.getUpdateBy())
               .set(PmMilestone::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmMilestone> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmMilestone::getId, ids)
               .eq(PmMilestone::getDelFlag, NOT_DELETED)
               .set(PmMilestone::getDelFlag, DELETED)
               .set(PmMilestone::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmMilestone> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmMilestone> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmMilestone::getProjectId, projectId);
        wrapper.eq(PmMilestone::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
