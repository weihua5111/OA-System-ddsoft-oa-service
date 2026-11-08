package org.flowengine.community.infrastructure.oa.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.model.oa.calendar.CalendarCollaborator;
import org.flowengine.community.domain.repository.oa.CalendarCollaboratorRepository;
import org.flowengine.community.infrastructure.oa.mapper.CalendarCollaboratorMapper;
import org.flowengine.community.infrastructure.oa.persistence.CalendarCollaboratorPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 20261107-chenweihua-日程协同人仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class CalendarCollaboratorRepositoryImpl implements CalendarCollaboratorRepository {

    private final CalendarCollaboratorMapper collaboratorMapper;

    @Override
    public List<CalendarCollaborator> findByEventId(Long eventId) {
        if (eventId == null) {
            return Collections.emptyList();
        }
        var wrapper = new LambdaQueryWrapper<CalendarCollaboratorPO>()
            .eq(CalendarCollaboratorPO::getEventId, eventId)
            .orderByAsc(CalendarCollaboratorPO::getCreateTime);
        return collaboratorMapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public List<CalendarCollaborator> findByEventIds(Collection<Long> eventIds) {
        if (eventIds == null || eventIds.isEmpty()) {
            return Collections.emptyList();
        }
        var wrapper = new LambdaQueryWrapper<CalendarCollaboratorPO>()
            .in(CalendarCollaboratorPO::getEventId, eventIds)
            .orderByAsc(CalendarCollaboratorPO::getCreateTime);
        return collaboratorMapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public List<Long> findEventIdsByUserId(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        var wrapper = new LambdaQueryWrapper<CalendarCollaboratorPO>()
            .eq(CalendarCollaboratorPO::getUserId, userId)
            .select(CalendarCollaboratorPO::getEventId);
        return collaboratorMapper.selectList(wrapper).stream()
            .map(CalendarCollaboratorPO::getEventId)
            .distinct()
            .toList();
    }

    @Override
    public void replaceAll(Long eventId, List<CalendarCollaborator> collaborators, Long operatorId) {
        if (eventId == null) {
            return;
        }
        Set<Long> targetUserIds = collaborators == null ? Set.of() : collaborators.stream()
            .map(CalendarCollaborator::getUserId)
            .filter(java.util.Objects::nonNull)
            .collect(Collectors.toSet());

        List<CalendarCollaboratorPO> existing = collaboratorMapper.selectList(
            new LambdaQueryWrapper<CalendarCollaboratorPO>().eq(CalendarCollaboratorPO::getEventId, eventId));

        // 1) 不在新名单里的旧记录：逻辑删除（@TableLogic，deleteById 即 UPDATE del_flag）
        for (CalendarCollaboratorPO po : existing) {
            if (!targetUserIds.contains(po.getUserId())) {
                collaboratorMapper.deleteById(po.getId());
            }
        }

        // 2) 新名单里尚未存在的：插入；已有的保持原记录不动（不重建、不刷新加入时间）
        Set<Long> existingUserIds = existing.stream()
            .filter(po -> "0".equals(po.getDelFlag()))
            .map(CalendarCollaboratorPO::getUserId)
            .collect(Collectors.toCollection(HashSet::new));
        LocalDateTime now = LocalDateTime.now();
        String operator = operatorId == null ? null : String.valueOf(operatorId);
        Set<Long> insertedInThisCall = new HashSet<>();
        for (CalendarCollaborator item : collaborators == null ? List.<CalendarCollaborator>of() : collaborators) {
            Long userId = item.getUserId();
            if (userId == null || existingUserIds.contains(userId) || !insertedInThisCall.add(userId)) {
                continue;
            }
            collaboratorMapper.insert(toPO(eventId, item, operator, now));
        }
    }

    @Override
    public void addIfAbsent(CalendarCollaborator collaborator, Long operatorId) {
        if (collaborator == null || collaborator.getEventId() == null || collaborator.getUserId() == null) {
            return;
        }
        long count = collaboratorMapper.selectCount(new LambdaQueryWrapper<CalendarCollaboratorPO>()
            .eq(CalendarCollaboratorPO::getEventId, collaborator.getEventId())
            .eq(CalendarCollaboratorPO::getUserId, collaborator.getUserId()));
        if (count > 0) {
            return;
        }
        collaboratorMapper.insert(toPO(collaborator.getEventId(), collaborator,
            operatorId == null ? null : String.valueOf(operatorId), LocalDateTime.now()));
    }

    @Override
    public void deleteByEventId(Long eventId) {
        if (eventId == null) {
            return;
        }
        collaboratorMapper.delete(new LambdaQueryWrapper<CalendarCollaboratorPO>()
            .eq(CalendarCollaboratorPO::getEventId, eventId));
    }

    private CalendarCollaboratorPO toPO(Long eventId, CalendarCollaborator item, String operator, LocalDateTime now) {
        CalendarCollaboratorPO po = new CalendarCollaboratorPO();
        po.setEventId(eventId);
        po.setUserId(item.getUserId());
        po.setUserName(item.getUserName());
        po.setAvatar(item.getAvatar());
        // OaBasePO 覆写字段未保留 @TableField(fill=...)，MP 自动填充不生效，这里显式赋值
        // （与 OaCalendarAppService 对日程主表的同一口径）。
        po.setCreateBy(operator);
        po.setCreateTime(now);
        po.setUpdateBy(operator);
        po.setUpdateTime(now);
        return po;
    }

    private CalendarCollaborator toDomain(CalendarCollaboratorPO po) {
        CalendarCollaborator item = new CalendarCollaborator();
        item.setId(po.getId());
        item.setEventId(po.getEventId());
        item.setUserId(po.getUserId());
        item.setUserName(po.getUserName());
        item.setAvatar(po.getAvatar());
        item.setCreateTime(po.getCreateTime());
        return item;
    }
}
