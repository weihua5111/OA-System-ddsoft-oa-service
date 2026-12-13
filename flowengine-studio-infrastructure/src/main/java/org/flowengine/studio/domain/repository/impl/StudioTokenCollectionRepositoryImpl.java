package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioTokenCollectionMapper;
import org.flowengine.infrastructure.studio.persistence.StudioTokenCollectionPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioTokenCollectionConverter;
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
        LambdaQueryWrapper<StudioTokenCollectionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioTokenCollectionPO::getProjectId, projectId)
               .eq(StudioTokenCollectionPO::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioTokenCollectionPO::getCreateTime);
        return StudioTokenCollectionConverter.toDomainList(studioTokenCollectionMapper.selectList(wrapper));
    }

    @Override
    public StudioTokenCollection selectById(Long id) {
        LambdaQueryWrapper<StudioTokenCollectionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioTokenCollectionPO::getId, id).eq(StudioTokenCollectionPO::getDelFlag, NOT_DELETED);
        return StudioTokenCollectionConverter.toDomain(studioTokenCollectionMapper.selectOne(wrapper));
    }

    @Override
    public int insert(StudioTokenCollection entity) {
        StudioTokenCollectionPO po = StudioTokenCollectionConverter.toPO(entity);
        int rows = studioTokenCollectionMapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(StudioTokenCollection entity) {
        return studioTokenCollectionMapper.updateById(StudioTokenCollectionConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioTokenCollectionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioTokenCollectionPO::getId, ids)
               .eq(StudioTokenCollectionPO::getDelFlag, NOT_DELETED)
               .set(StudioTokenCollectionPO::getDelFlag, DELETED)
               .set(StudioTokenCollectionPO::getUpdateTime, LocalDateTime.now());
        int rows = studioTokenCollectionMapper.update(null, wrapper);
        log.debug("[StudioTokenCollection] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioTokenCollectionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioTokenCollectionPO::getProjectId, projectId)
               .eq(StudioTokenCollectionPO::getDelFlag, NOT_DELETED)
               .set(StudioTokenCollectionPO::getDelFlag, DELETED)
               .set(StudioTokenCollectionPO::getUpdateTime, LocalDateTime.now());
        int rows = studioTokenCollectionMapper.update(null, wrapper);
        log.debug("[StudioTokenCollection] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }
}
