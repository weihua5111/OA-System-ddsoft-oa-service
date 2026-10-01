package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioComponentSetMapper;
import org.flowengine.studio.domain.model.entity.StudioComponentSet;
import org.flowengine.studio.domain.repository.StudioComponentSetRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 组件集仓储实现（DDD Infrastructure 层）
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioComponentSetRepositoryImpl implements StudioComponentSetRepository {

    private final StudioComponentSetMapper studioComponentSetMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public List<StudioComponentSet> selectListByProject(Long projectId) {
        LambdaQueryWrapper<StudioComponentSet> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComponentSet::getProjectId, projectId)
               .eq(StudioComponentSet::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioComponentSet::getCreateTime);
        return studioComponentSetMapper.selectList(wrapper);
    }

    @Override
    public StudioComponentSet selectById(Long id) {
        LambdaQueryWrapper<StudioComponentSet> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComponentSet::getId, id).eq(StudioComponentSet::getDelFlag, NOT_DELETED);
        return studioComponentSetMapper.selectOne(wrapper);
    }

    @Override
    public int insert(StudioComponentSet entity) {
        return studioComponentSetMapper.insert(entity);
    }

    @Override
    public int updateById(StudioComponentSet entity) {
        return studioComponentSetMapper.updateById(entity);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioComponentSet> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioComponentSet::getId, ids)
               .eq(StudioComponentSet::getDelFlag, NOT_DELETED)
               .set(StudioComponentSet::getDelFlag, DELETED)
               .set(StudioComponentSet::getUpdateTime, LocalDateTime.now());
        int rows = studioComponentSetMapper.update(null, wrapper);
        log.debug("[StudioComponentSet] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioComponentSet> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioComponentSet::getProjectId, projectId)
               .eq(StudioComponentSet::getDelFlag, NOT_DELETED)
               .set(StudioComponentSet::getDelFlag, DELETED)
               .set(StudioComponentSet::getUpdateTime, LocalDateTime.now());
        int rows = studioComponentSetMapper.update(null, wrapper);
        log.debug("[StudioComponentSet] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }
}
