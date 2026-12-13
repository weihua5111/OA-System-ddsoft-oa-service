package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioComponentMapper;
import org.flowengine.infrastructure.studio.persistence.StudioComponentPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioComponentConverter;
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
        LambdaQueryWrapper<StudioComponentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComponentPO::getProjectId, projectId)
               .eq(StudioComponentPO::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioComponentPO::getCreateTime);
        return StudioComponentConverter.toDomainList(studioComponentMapper.selectList(wrapper));
    }

    @Override
    public List<StudioComponent> selectListBySet(Long setId) {
        LambdaQueryWrapper<StudioComponentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComponentPO::getSetId, setId)
               .eq(StudioComponentPO::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioComponentPO::getCreateTime);
        return StudioComponentConverter.toDomainList(studioComponentMapper.selectList(wrapper));
    }

    @Override
    public StudioComponent selectById(Long id) {
        LambdaQueryWrapper<StudioComponentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComponentPO::getId, id).eq(StudioComponentPO::getDelFlag, NOT_DELETED);
        return StudioComponentConverter.toDomain(studioComponentMapper.selectOne(wrapper));
    }

    @Override
    public int insert(StudioComponent entity) {
        StudioComponentPO po = StudioComponentConverter.toPO(entity);
        int rows = studioComponentMapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(StudioComponent entity) {
        return studioComponentMapper.updateById(StudioComponentConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioComponentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioComponentPO::getId, ids)
               .eq(StudioComponentPO::getDelFlag, NOT_DELETED)
               .set(StudioComponentPO::getDelFlag, DELETED)
               .set(StudioComponentPO::getUpdateTime, LocalDateTime.now());
        int rows = studioComponentMapper.update(null, wrapper);
        log.debug("[StudioComponent] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioComponentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioComponentPO::getProjectId, projectId)
               .eq(StudioComponentPO::getDelFlag, NOT_DELETED)
               .set(StudioComponentPO::getDelFlag, DELETED)
               .set(StudioComponentPO::getUpdateTime, LocalDateTime.now());
        int rows = studioComponentMapper.update(null, wrapper);
        log.debug("[StudioComponent] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }
}
