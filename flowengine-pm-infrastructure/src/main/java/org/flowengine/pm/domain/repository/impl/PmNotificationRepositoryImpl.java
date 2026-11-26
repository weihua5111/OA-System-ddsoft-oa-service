package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmNotificationMapper;
import org.flowengine.pm.domain.model.entity.PmNotification;
import org.flowengine.pm.domain.repository.PmNotificationRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_notification 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmNotificationRepositoryImpl implements PmNotificationRepository {

    private final PmNotificationMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmNotification selectById(Long id) {
        LambdaQueryWrapper<PmNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmNotification::getId, id);
        wrapper.eq(PmNotification::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmNotification> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmNotification::getId, ids);
        wrapper.eq(PmNotification::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmNotification> selectList(LambdaQueryWrapper<PmNotification> wrapper) {
        wrapper.eq(PmNotification::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmNotification> selectPage(IPage<PmNotification> page, LambdaQueryWrapper<PmNotification> wrapper) {
        wrapper.eq(PmNotification::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmNotification> wrapper) {
        wrapper.eq(PmNotification::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmNotification entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmNotification patch) {
        LambdaUpdateWrapper<PmNotification> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmNotification::getId, patch.getId());
        wrapper.eq(PmNotification::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getUserId() != null, PmNotification::getUserId, patch.getUserId())
               .set(patch.getProjectId() != null, PmNotification::getProjectId, patch.getProjectId())
               .set(patch.getEventType() != null, PmNotification::getEventType, patch.getEventType())
               .set(patch.getTitle() != null, PmNotification::getTitle, patch.getTitle())
               .set(patch.getContent() != null, PmNotification::getContent, patch.getContent())
               .set(patch.getTargetType() != null, PmNotification::getTargetType, patch.getTargetType())
               .set(patch.getTargetId() != null, PmNotification::getTargetId, patch.getTargetId())
               .set(patch.getIsRead() != null, PmNotification::getIsRead, patch.getIsRead())
               .set(PmNotification::getUpdateBy, patch.getUpdateBy())
               .set(PmNotification::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmNotification> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmNotification::getId, ids)
               .eq(PmNotification::getDelFlag, NOT_DELETED)
               .set(PmNotification::getDelFlag, DELETED)
               .set(PmNotification::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int markAllRead(Long userId, String updateBy) {
        LambdaUpdateWrapper<PmNotification> wrapper = new LambdaUpdateWrapper<>();
        // is_read：0未读 1已读（与 del_flag 常量语义无关，不复用）
        wrapper.eq(PmNotification::getUserId, userId)
               .eq(PmNotification::getIsRead, "0")
               .eq(PmNotification::getDelFlag, NOT_DELETED)
               .set(PmNotification::getIsRead, "1")
               .set(PmNotification::getUpdateBy, updateBy)
               .set(PmNotification::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmNotification> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmNotification::getProjectId, projectId);
        wrapper.eq(PmNotification::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
