package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.studio.mapper.StudioUserPreferenceMapper;
import org.flowengine.studio.domain.model.entity.StudioUserPreference;
import org.flowengine.studio.domain.repository.StudioUserPreferenceRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Studio 用户偏好仓储实现（DDD Infrastructure 层）
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioUserPreferenceRepositoryImpl implements StudioUserPreferenceRepository {

    private final StudioUserPreferenceMapper studioUserPreferenceMapper;

    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public List<StudioUserPreference> selectListByUser(Long userId) {
        LambdaQueryWrapper<StudioUserPreference> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioUserPreference::getUserId, userId)
               .eq(StudioUserPreference::getDelFlag, NOT_DELETED)
               .orderByAsc(StudioUserPreference::getPreferenceKey);
        return studioUserPreferenceMapper.selectList(wrapper);
    }

    @Override
    public int save(StudioUserPreference entity) {
        // 自定义 @Insert 不经 MP 的 ASSIGN_ID 生成，主键由应用侧雪花补齐（与项目既有用法一致）
        if (entity.getId() == null) {
            entity.setId(IdWorker.getId());
        }
        // 20261001-chenweihua: del_flag 为 NOT NULL 列，漏传会 INSERT NULL 触发约束异常；
        // 仓储层兜底为未删除，调用方无需感知（部分唯一索引也只命中未删行）
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        entity.setUpdateTime(LocalDateTime.now());
        return studioUserPreferenceMapper.save(entity);
    }

    @Override
    public int deleteByUserAndKey(Long userId, String key) {
        LambdaUpdateWrapper<StudioUserPreference> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioUserPreference::getUserId, userId)
               .eq(StudioUserPreference::getPreferenceKey, key)
               .eq(StudioUserPreference::getDelFlag, NOT_DELETED)
               .set(StudioUserPreference::getDelFlag, DELETED)
               .set(StudioUserPreference::getUpdateTime, LocalDateTime.now());
        int rows = studioUserPreferenceMapper.update(null, wrapper);
        log.debug("[StudioUserPreference] 删除偏好 key={} userId={}, rows={}", key, userId, rows);
        return rows;
    }
}