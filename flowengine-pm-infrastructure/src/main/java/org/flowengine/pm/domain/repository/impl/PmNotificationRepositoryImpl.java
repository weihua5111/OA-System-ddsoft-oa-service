package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.LocalDate;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmNotificationMapper;
import org.flowengine.pm.domain.model.entity.PmNotification;
import org.flowengine.infrastructure.pm.persistence.PmNotificationPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmNotificationConverter;
import org.flowengine.pm.domain.repository.PmNotificationRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_notification 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmNotificationRepositoryImpl implements PmNotificationRepository {

    private final PmNotificationMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmNotification selectById(Long id) {
        LambdaQueryWrapper<PmNotificationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmNotificationPO::getId, id);
        wrapper.eq(PmNotificationPO::getDelFlag, NOT_DELETED);
        return PmNotificationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmNotification> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmNotificationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmNotificationPO::getId, ids);
        wrapper.eq(PmNotificationPO::getDelFlag, NOT_DELETED);
        return PmNotificationConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public PageResult<PmNotification> selectPageByUserId(int pageNum, int pageSize, Long userId, String isRead) {
        LambdaQueryWrapper<PmNotificationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmNotificationPO::getUserId, userId);
        wrapper.eq(StringUtils.isNotBlank(isRead), PmNotificationPO::getIsRead, isRead);
        wrapper.orderByDesc(PmNotificationPO::getCreateTime);
        wrapper.eq(PmNotificationPO::getDelFlag, NOT_DELETED);
        Page<PmNotificationPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(PmNotificationConverter.toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public long countByUserIdAndIsRead(Long userId, String isRead) {
        LambdaQueryWrapper<PmNotificationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmNotificationPO::getUserId, userId).eq(PmNotificationPO::getIsRead, isRead);
        wrapper.eq(PmNotificationPO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public List<PmNotification> selectSentTodayByTargetTypeAndEventTypes(String targetType, List<String> eventTypes) {
        if (eventTypes == null || eventTypes.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmNotificationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmNotificationPO::getTargetType, targetType)
               .in(PmNotificationPO::getEventType, eventTypes)
               .ge(PmNotificationPO::getCreateTime, LocalDate.now().atStartOfDay());
        wrapper.eq(PmNotificationPO::getDelFlag, NOT_DELETED);
        return PmNotificationConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmNotification entity) {
        PmNotificationPO po = PmNotificationConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmNotification patch) {
        LambdaUpdateWrapper<PmNotificationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmNotificationPO::getId, patch.getId());
        wrapper.eq(PmNotificationPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getUserId() != null, PmNotificationPO::getUserId, patch.getUserId())
               .set(patch.getProjectId() != null, PmNotificationPO::getProjectId, patch.getProjectId())
               .set(patch.getEventType() != null, PmNotificationPO::getEventType, patch.getEventType())
               .set(patch.getTitle() != null, PmNotificationPO::getTitle, patch.getTitle())
               .set(patch.getContent() != null, PmNotificationPO::getContent, patch.getContent())
               .set(patch.getTargetType() != null, PmNotificationPO::getTargetType, patch.getTargetType())
               .set(patch.getTargetId() != null, PmNotificationPO::getTargetId, patch.getTargetId())
               .set(patch.getIsRead() != null, PmNotificationPO::getIsRead, patch.getIsRead())
               .set(PmNotificationPO::getUpdateBy, patch.getUpdateBy())
               .set(PmNotificationPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmNotificationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmNotificationPO::getId, ids)
               .eq(PmNotificationPO::getDelFlag, NOT_DELETED)
               .set(PmNotificationPO::getDelFlag, DELETED)
               .set(PmNotificationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int markAllRead(Long userId, String updateBy) {
        LambdaUpdateWrapper<PmNotificationPO> wrapper = new LambdaUpdateWrapper<>();
        // is_read：0未读 1已读（与 del_flag 常量语义无关，不复用）
        wrapper.eq(PmNotificationPO::getUserId, userId)
               .eq(PmNotificationPO::getIsRead, "0")
               .eq(PmNotificationPO::getDelFlag, NOT_DELETED)
               .set(PmNotificationPO::getIsRead, "1")
               .set(PmNotificationPO::getUpdateBy, updateBy)
               .set(PmNotificationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmNotification> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmNotificationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmNotificationPO::getProjectId, projectId);
        wrapper.eq(PmNotificationPO::getDelFlag, NOT_DELETED);
        return PmNotificationConverter.toDomainList(mapper.selectList(wrapper));
    }
}
