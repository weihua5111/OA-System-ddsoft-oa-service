package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmBaselineMapper;
import org.flowengine.pm.domain.model.entity.PmBaseline;
import org.flowengine.pm.domain.repository.PmBaselineRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_baseline 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmBaselineRepositoryImpl implements PmBaselineRepository {

    private final PmBaselineMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmBaseline selectById(Long id) {
        LambdaQueryWrapper<PmBaseline> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBaseline::getId, id);
        wrapper.eq(PmBaseline::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmBaseline> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmBaseline> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmBaseline::getId, ids);
        wrapper.eq(PmBaseline::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmBaseline> selectList(LambdaQueryWrapper<PmBaseline> wrapper) {
        wrapper.eq(PmBaseline::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmBaseline> selectPage(IPage<PmBaseline> page, LambdaQueryWrapper<PmBaseline> wrapper) {
        wrapper.eq(PmBaseline::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmBaseline> wrapper) {
        wrapper.eq(PmBaseline::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmBaseline entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmBaseline patch) {
        LambdaUpdateWrapper<PmBaseline> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmBaseline::getId, patch.getId());
        wrapper.eq(PmBaseline::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmBaseline::getProjectId, patch.getProjectId())
               .set(patch.getVersionNo() != null, PmBaseline::getVersionNo, patch.getVersionNo())
               .set(patch.getName() != null, PmBaseline::getName, patch.getName())
               .set(patch.getChangeId() != null, PmBaseline::getChangeId, patch.getChangeId())
               .set(patch.getFrozenId() != null, PmBaseline::getFrozenId, patch.getFrozenId())
               .set(patch.getFrozenName() != null, PmBaseline::getFrozenName, patch.getFrozenName())
               .set(patch.getFrozenAt() != null, PmBaseline::getFrozenAt, patch.getFrozenAt())
               .set(patch.getRemark() != null, PmBaseline::getRemark, patch.getRemark())
               .set(PmBaseline::getUpdateBy, patch.getUpdateBy())
               .set(PmBaseline::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmBaseline> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmBaseline::getId, ids)
               .eq(PmBaseline::getDelFlag, NOT_DELETED)
               .set(PmBaseline::getDelFlag, DELETED)
               .set(PmBaseline::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmBaseline> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmBaseline> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBaseline::getProjectId, projectId);
        wrapper.eq(PmBaseline::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
