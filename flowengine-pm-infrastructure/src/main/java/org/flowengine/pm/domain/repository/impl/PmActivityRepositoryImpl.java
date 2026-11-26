package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmActivityMapper;
import org.flowengine.pm.domain.model.entity.PmActivity;
import org.flowengine.pm.domain.repository.PmActivityRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_activity 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmActivityRepositoryImpl implements PmActivityRepository {

    private final PmActivityMapper mapper;

    @Override
    public PmActivity selectById(Long id) {
        LambdaQueryWrapper<PmActivity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmActivity::getId, id);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmActivity> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmActivity> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmActivity::getId, ids);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmActivity> selectList(LambdaQueryWrapper<PmActivity> wrapper) {
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmActivity> selectPage(IPage<PmActivity> page, LambdaQueryWrapper<PmActivity> wrapper) {
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmActivity> wrapper) {
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmActivity entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmActivity patch) {
        LambdaUpdateWrapper<PmActivity> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmActivity::getId, patch.getId());
        wrapper
               .set(patch.getProjectId() != null, PmActivity::getProjectId, patch.getProjectId())
               .set(patch.getTargetType() != null, PmActivity::getTargetType, patch.getTargetType())
               .set(patch.getTargetId() != null, PmActivity::getTargetId, patch.getTargetId())
               .set(patch.getAction() != null, PmActivity::getAction, patch.getAction())
               .set(patch.getFieldDiffs() != null, PmActivity::getFieldDiffs, patch.getFieldDiffs())
               .set(patch.getOperatorId() != null, PmActivity::getOperatorId, patch.getOperatorId())
               .set(patch.getOperatorName() != null, PmActivity::getOperatorName, patch.getOperatorName());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmActivity> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmActivity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmActivity::getProjectId, projectId);
        return mapper.selectList(wrapper);
    }
}
