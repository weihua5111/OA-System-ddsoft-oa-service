package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.studio.mapper.StudioComponentSetMapper;
import org.flowengine.infrastructure.studio.persistence.StudioComponentSetPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioComponentSetConverter;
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
        LambdaQueryWrapper<StudioComponentSetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComponentSetPO::getProjectId, projectId)
               .eq(StudioComponentSetPO::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioComponentSetPO::getCreateTime);
        return StudioComponentSetConverter.toDomainList(studioComponentSetMapper.selectList(wrapper));
    }

    @Override
    public StudioComponentSet selectById(Long id) {
        LambdaQueryWrapper<StudioComponentSetPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioComponentSetPO::getId, id).eq(StudioComponentSetPO::getDelFlag, NOT_DELETED);
        return StudioComponentSetConverter.toDomain(studioComponentSetMapper.selectOne(wrapper));
    }

    @Override
    public int insert(StudioComponentSet entity) {
        StudioComponentSetPO po = StudioComponentSetConverter.toPO(entity);
        int rows = studioComponentSetMapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(StudioComponentSet entity) {
        return studioComponentSetMapper.updateById(StudioComponentSetConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioComponentSetPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioComponentSetPO::getId, ids)
               .eq(StudioComponentSetPO::getDelFlag, NOT_DELETED)
               .set(StudioComponentSetPO::getDelFlag, DELETED)
               .set(StudioComponentSetPO::getUpdateTime, LocalDateTime.now());
        int rows = studioComponentSetMapper.update(null, wrapper);
        log.debug("[StudioComponentSet] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioComponentSetPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioComponentSetPO::getProjectId, projectId)
               .eq(StudioComponentSetPO::getDelFlag, NOT_DELETED)
               .set(StudioComponentSetPO::getDelFlag, DELETED)
               .set(StudioComponentSetPO::getUpdateTime, LocalDateTime.now());
        int rows = studioComponentSetMapper.update(null, wrapper);
        log.debug("[StudioComponentSet] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }
}
