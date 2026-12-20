package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioProjectPreferenceMapper;
import org.flowengine.infrastructure.studio.persistence.StudioProjectPreferencePO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioProjectPreferenceConverter;
import org.flowengine.studio.domain.model.entity.StudioProjectPreference;
import org.flowengine.studio.domain.repository.StudioProjectPreferenceRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Studio 项目级偏好仓储实现（DDD Infrastructure 层）
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioProjectPreferenceRepositoryImpl implements StudioProjectPreferenceRepository {

    private final StudioProjectPreferenceMapper studioProjectPreferenceMapper;

    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public List<StudioProjectPreference> selectListByProject(Long projectId) {
        LambdaQueryWrapper<StudioProjectPreferencePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioProjectPreferencePO::getProjectId, projectId)
               .eq(StudioProjectPreferencePO::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioProjectPreferencePO::getPreferenceKey);
        return StudioProjectPreferenceConverter.toDomainList(studioProjectPreferenceMapper.selectList(wrapper));
    }

    @Override
    public int saveBatch(List<StudioProjectPreference> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now();
        List<StudioProjectPreferencePO> rows = new ArrayList<>(entities.size());
        for (StudioProjectPreference entity : entities) {
            // 自定义 @Insert 不经 MP 的 ASSIGN_ID 生成，主键由应用侧雪花补齐（与项目既有用法一致）
            if (entity.getId() == null) {
                entity.setId(IdWorker.getId());
            }
            // del_flag 为 NOT NULL 列，漏传会 INSERT NULL 触发约束异常；
            // 仓储层兜底为未删除，调用方无需感知（部分唯一索引也只命中未删行）
            if (entity.getDelFlag() == null) {
                entity.setDelFlag(NOT_DELETED);
            }
            entity.setUpdateTime(now);
            rows.add(StudioProjectPreferenceConverter.toPO(entity));
        }
        return studioProjectPreferenceMapper.saveBatch(rows);
    }

    @Override
    public int deleteByProjectAndKey(Long projectId, String key) {
        LambdaUpdateWrapper<StudioProjectPreferencePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioProjectPreferencePO::getProjectId, projectId)
               .eq(StudioProjectPreferencePO::getPreferenceKey, key)
               .eq(StudioProjectPreferencePO::getDelFlag, NOT_DELETED)
               .set(StudioProjectPreferencePO::getDelFlag, DELETED)
               .set(StudioProjectPreferencePO::getUpdateTime, LocalDateTime.now());
        int rows = studioProjectPreferenceMapper.update(null, wrapper);
        log.debug("[StudioProjectPreference] 删除偏好 key={} projectId={}, rows={}", key, projectId, rows);
        return rows;
    }

    /**
     * 删项目级联清该项目全部偏好，与单键删除同一套 del_flag 语义。
     */
    @Override
    public int deleteByProjectId(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioProjectPreferencePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioProjectPreferencePO::getProjectId, projectId)
               .eq(StudioProjectPreferencePO::getDelFlag, NOT_DELETED)
               .set(StudioProjectPreferencePO::getDelFlag, DELETED)
               .set(StudioProjectPreferencePO::getUpdateTime, LocalDateTime.now());
        int rows = studioProjectPreferenceMapper.update(null, wrapper);
        log.debug("[StudioProjectPreference] 项目级联逻辑删除 {} 条记录, projectId={}", rows, projectId);
        return rows;
    }
}