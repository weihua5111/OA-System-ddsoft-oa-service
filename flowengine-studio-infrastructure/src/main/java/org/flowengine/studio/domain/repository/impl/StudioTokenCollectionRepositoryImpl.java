package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioTokenCollectionMapper;
import org.flowengine.studio.domain.model.entity.StudioTokenCollection;
import org.flowengine.studio.domain.repository.StudioTokenCollectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 变量集合仓储实现（DDD Infrastructure 层）
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioTokenCollectionRepositoryImpl implements StudioTokenCollectionRepository {

    private final StudioTokenCollectionMapper studioTokenCollectionMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public List<StudioTokenCollection> selectListByProject(Long projectId) {
        LambdaQueryWrapper<StudioTokenCollection> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioTokenCollection::getProjectId, projectId)
               .eq(StudioTokenCollection::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioTokenCollection::getCreateTime);
        return studioTokenCollectionMapper.selectList(wrapper);
    }

    @Override
    public StudioTokenCollection selectById(Long id) {
        LambdaQueryWrapper<StudioTokenCollection> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioTokenCollection::getId, id).eq(StudioTokenCollection::getDelFlag, NOT_DELETED);
        return studioTokenCollectionMapper.selectOne(wrapper);
    }

    @Override
    public int insert(StudioTokenCollection entity) {
        return studioTokenCollectionMapper.insert(entity);
    }

    @Override
    public int updateById(StudioTokenCollection entity) {
        return studioTokenCollectionMapper.updateById(entity);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioTokenCollection> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioTokenCollection::getId, ids)
               .eq(StudioTokenCollection::getDelFlag, NOT_DELETED)
               .set(StudioTokenCollection::getDelFlag, DELETED)
               .set(StudioTokenCollection::getUpdateTime, LocalDateTime.now());
        int rows = studioTokenCollectionMapper.update(null, wrapper);
        log.debug("[StudioTokenCollection] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioTokenCollection> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioTokenCollection::getProjectId, projectId)
               .eq(StudioTokenCollection::getDelFlag, NOT_DELETED)
               .set(StudioTokenCollection::getDelFlag, DELETED)
               .set(StudioTokenCollection::getUpdateTime, LocalDateTime.now());
        int rows = studioTokenCollectionMapper.update(null, wrapper);
        log.debug("[StudioTokenCollection] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }
}
