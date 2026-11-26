package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmViewConfigMapper;
import org.flowengine.pm.domain.model.entity.PmViewConfig;
import org.flowengine.pm.domain.repository.PmViewConfigRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_view_config 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmViewConfigRepositoryImpl implements PmViewConfigRepository {

    private final PmViewConfigMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmViewConfig selectById(Long id) {
        LambdaQueryWrapper<PmViewConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmViewConfig::getId, id);
        wrapper.eq(PmViewConfig::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmViewConfig> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmViewConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmViewConfig::getId, ids);
        wrapper.eq(PmViewConfig::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmViewConfig> selectList(LambdaQueryWrapper<PmViewConfig> wrapper) {
        wrapper.eq(PmViewConfig::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmViewConfig> selectPage(IPage<PmViewConfig> page, LambdaQueryWrapper<PmViewConfig> wrapper) {
        wrapper.eq(PmViewConfig::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmViewConfig> wrapper) {
        wrapper.eq(PmViewConfig::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmViewConfig entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmViewConfig patch) {
        LambdaUpdateWrapper<PmViewConfig> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmViewConfig::getId, patch.getId());
        wrapper.eq(PmViewConfig::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmViewConfig::getProjectId, patch.getProjectId())
               .set(patch.getUserId() != null, PmViewConfig::getUserId, patch.getUserId())
               .set(patch.getViewType() != null, PmViewConfig::getViewType, patch.getViewType())
               .set(patch.getName() != null, PmViewConfig::getName, patch.getName())
               .set(patch.getScope() != null, PmViewConfig::getScope, patch.getScope())
               .set(patch.getConfigJson() != null, PmViewConfig::getConfigJson, patch.getConfigJson())
               .set(PmViewConfig::getUpdateBy, patch.getUpdateBy())
               .set(PmViewConfig::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmViewConfig> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmViewConfig::getId, ids)
               .eq(PmViewConfig::getDelFlag, NOT_DELETED)
               .set(PmViewConfig::getDelFlag, DELETED)
               .set(PmViewConfig::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmViewConfig> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmViewConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmViewConfig::getProjectId, projectId);
        wrapper.eq(PmViewConfig::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
