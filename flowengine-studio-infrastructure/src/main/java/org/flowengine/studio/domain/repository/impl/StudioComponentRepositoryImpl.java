package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioComponentMapper;
import org.flowengine.studio.domain.model.entity.StudioComponent;
import org.flowengine.studio.domain.repository.StudioComponentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 组件仓储实现（DDD Infrastructure 层）
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioComponentRepositoryImpl implements StudioComponentRepository {

    private final StudioComponentMapper studioComponentMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public List<StudioComponent> selectListByProject(Long projectId) {
        LambdaQueryWrapper<StudioComponent> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComponent::getProjectId, projectId)
               .eq(StudioComponent::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioComponent::getCreateTime);
        return studioComponentMapper.selectList(wrapper);
    }

    @Override
    public List<StudioComponent> selectListBySet(Long setId) {
        LambdaQueryWrapper<StudioComponent> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComponent::getSetId, setId)
               .eq(StudioComponent::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioComponent::getCreateTime);
        return studioComponentMapper.selectList(wrapper);
    }

    @Override
    public StudioComponent selectById(Long id) {
        LambdaQueryWrapper<StudioComponent> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComponent::getId, id).eq(StudioComponent::getDelFlag, NOT_DELETED);
        return studioComponentMapper.selectOne(wrapper);
    }

    @Override
    public int insert(StudioComponent entity) {
        return studioComponentMapper.insert(entity);
    }

    @Override
    public int updateById(StudioComponent entity) {
        return studioComponentMapper.updateById(entity);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioComponent> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioComponent::getId, ids)
               .eq(StudioComponent::getDelFlag, NOT_DELETED)
               .set(StudioComponent::getDelFlag, DELETED)
               .set(StudioComponent::getUpdateTime, LocalDateTime.now());
        int rows = studioComponentMapper.update(null, wrapper);
        log.debug("[StudioComponent] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioComponent> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioComponent::getProjectId, projectId)
               .eq(StudioComponent::getDelFlag, NOT_DELETED)
               .set(StudioComponent::getDelFlag, DELETED)
               .set(StudioComponent::getUpdateTime, LocalDateTime.now());
        int rows = studioComponentMapper.update(null, wrapper);
        log.debug("[StudioComponent] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }
}
