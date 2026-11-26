package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmTaskDepMapper;
import org.flowengine.pm.domain.model.entity.PmTaskDep;
import org.flowengine.pm.domain.repository.PmTaskDepRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_task_dep 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmTaskDepRepositoryImpl implements PmTaskDepRepository {

    private final PmTaskDepMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmTaskDep selectById(Long id) {
        LambdaQueryWrapper<PmTaskDep> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTaskDep::getId, id);
        wrapper.eq(PmTaskDep::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmTaskDep> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmTaskDep> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmTaskDep::getId, ids);
        wrapper.eq(PmTaskDep::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmTaskDep> selectList(LambdaQueryWrapper<PmTaskDep> wrapper) {
        wrapper.eq(PmTaskDep::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmTaskDep> selectPage(IPage<PmTaskDep> page, LambdaQueryWrapper<PmTaskDep> wrapper) {
        wrapper.eq(PmTaskDep::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmTaskDep> wrapper) {
        wrapper.eq(PmTaskDep::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmTaskDep entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmTaskDep patch) {
        LambdaUpdateWrapper<PmTaskDep> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmTaskDep::getId, patch.getId());
        wrapper.eq(PmTaskDep::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmTaskDep::getProjectId, patch.getProjectId())
               .set(patch.getPredId() != null, PmTaskDep::getPredId, patch.getPredId())
               .set(patch.getSuccId() != null, PmTaskDep::getSuccId, patch.getSuccId())
               .set(patch.getDepType() != null, PmTaskDep::getDepType, patch.getDepType())
               .set(patch.getLagDays() != null, PmTaskDep::getLagDays, patch.getLagDays())
               .set(PmTaskDep::getUpdateBy, patch.getUpdateBy())
               .set(PmTaskDep::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmTaskDep> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmTaskDep::getId, ids)
               .eq(PmTaskDep::getDelFlag, NOT_DELETED)
               .set(PmTaskDep::getDelFlag, DELETED)
               .set(PmTaskDep::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmTaskDep> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmTaskDep> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTaskDep::getProjectId, projectId);
        wrapper.eq(PmTaskDep::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
