package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmIterationMapper;
import org.flowengine.pm.domain.model.entity.PmIteration;
import org.flowengine.pm.domain.repository.PmIterationRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_iteration 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmIterationRepositoryImpl implements PmIterationRepository {

    private final PmIterationMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmIteration selectById(Long id) {
        LambdaQueryWrapper<PmIteration> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmIteration::getId, id);
        wrapper.eq(PmIteration::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmIteration> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmIteration> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmIteration::getId, ids);
        wrapper.eq(PmIteration::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmIteration> selectList(LambdaQueryWrapper<PmIteration> wrapper) {
        wrapper.eq(PmIteration::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmIteration> selectPage(IPage<PmIteration> page, LambdaQueryWrapper<PmIteration> wrapper) {
        wrapper.eq(PmIteration::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmIteration> wrapper) {
        wrapper.eq(PmIteration::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmIteration entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmIteration patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmIteration> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmIteration::getId, patch.getId());
        wrapper.eq(PmIteration::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmIteration::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmIteration::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, PmIteration::getName, patch.getName())
               .set(patch.getGoal() != null, PmIteration::getGoal, patch.getGoal())
               .set(patch.getStartDate() != null, PmIteration::getStartDate, patch.getStartDate())
               .set(patch.getEndDate() != null, PmIteration::getEndDate, patch.getEndDate())
               .set(patch.getCapacityPoints() != null, PmIteration::getCapacityPoints, patch.getCapacityPoints())
               .set(patch.getCapacityHours() != null, PmIteration::getCapacityHours, patch.getCapacityHours())
               .set(patch.getStatus() != null, PmIteration::getStatus, patch.getStatus())
               .set(PmIteration::getUpdateBy, patch.getUpdateBy())
               .set(PmIteration::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmIteration> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmIteration::getId, ids)
               .eq(PmIteration::getDelFlag, NOT_DELETED)
               .set(PmIteration::getDelFlag, DELETED)
               .set(PmIteration::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmIteration> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmIteration> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmIteration::getProjectId, projectId);
        wrapper.eq(PmIteration::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
