package org.flowengine.community.infrastructure.oa.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.CalendarEventRepository;
import org.flowengine.community.domain.model.oa.calendar.CalendarEvent;
import org.flowengine.community.infrastructure.oa.mapper.CalendarEventMapper;
import org.flowengine.community.infrastructure.oa.persistence.CalendarEventPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 日历事件仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class CalendarEventRepositoryImpl implements CalendarEventRepository {

    private final CalendarEventMapper eventMapper;

    @Override
    public Optional<CalendarEvent> findById(String id) {
        CalendarEventPO po = eventMapper.selectById(Long.valueOf(id));
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<CalendarEvent> findByIds(java.util.Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return eventMapper.selectBatchIds(ids).stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<CalendarEvent> findByUserId(String userId) {
        var wrapper = new LambdaQueryWrapper<CalendarEventPO>()
            .eq(CalendarEventPO::getUserId, userId != null ? Long.valueOf(userId) : null)
            .orderByAsc(CalendarEventPO::getStartTime);
        return eventMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<CalendarEvent> findByDateRange(String userId, String startDate, String endDate) {
        LocalDateTime start = LocalDateTime.parse(startDate + "T00:00:00");
        LocalDateTime end = LocalDateTime.parse(endDate + "T23:59:59");
        
        var wrapper = new LambdaQueryWrapper<CalendarEventPO>()
            .eq(CalendarEventPO::getUserId, userId != null ? Long.valueOf(userId) : null)
            .between(CalendarEventPO::getStartTime, start, end)
            .orderByAsc(CalendarEventPO::getStartTime);
        return eventMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<CalendarEvent> findByUserIdAndRange(Long userId, LocalDateTime start, LocalDateTime end) {
        var wrapper = new LambdaQueryWrapper<CalendarEventPO>()
            .eq(CalendarEventPO::getUserId, userId)
            .lt(CalendarEventPO::getStartTime, end)
            .and(inner -> inner.isNull(CalendarEventPO::getEndTime)
                .or()
                .ge(CalendarEventPO::getEndTime, start))
            .orderByAsc(CalendarEventPO::getStartTime);
        return eventMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<CalendarEvent> findRecurringByUserId(Long userId, LocalDateTime before) {
        var wrapper = new LambdaQueryWrapper<CalendarEventPO>()
            .eq(CalendarEventPO::getUserId, userId)
            .lt(CalendarEventPO::getStartTime, before)
            .isNotNull(CalendarEventPO::getRecurrenceRule)
            .ne(CalendarEventPO::getRecurrenceRule, "NONE")
            .orderByAsc(CalendarEventPO::getStartTime);
        return eventMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<CalendarEvent> findByKeyword(String keyword, String userId) {
        var wrapper = new LambdaQueryWrapper<CalendarEventPO>()
            .eq(CalendarEventPO::getUserId, userId != null ? Long.valueOf(userId) : null)
            .like(CalendarEventPO::getTitle, keyword)
            .orderByAsc(CalendarEventPO::getStartTime);
        return eventMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<CalendarEvent> findByType(String eventType, String userId) {
        var wrapper = new LambdaQueryWrapper<CalendarEventPO>()
            .eq(CalendarEventPO::getUserId, userId != null ? Long.valueOf(userId) : null)
            .eq(CalendarEventPO::getEventType, eventType)
            .orderByAsc(CalendarEventPO::getStartTime);
        return eventMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public CalendarEvent save(CalendarEvent event) {
        CalendarEventPO po = toPO(event);
        if (event.getId() == null) {
            eventMapper.insert(po);
        } else {
            // updateById 默认忽略 null 字段，编辑时清空结束时间/提醒/地点等将无法落库，
            // 因此对可清空字段显式 set。
            var wrapper = new LambdaUpdateWrapper<CalendarEventPO>()
                .eq(CalendarEventPO::getId, po.getId())
                .set(CalendarEventPO::getTitle, po.getTitle())
                .set(CalendarEventPO::getStartTime, po.getStartTime())
                .set(CalendarEventPO::getEndTime, po.getEndTime())
                .set(CalendarEventPO::getEventType, po.getEventType())
                .set(CalendarEventPO::getContent, po.getContent())
                .set(CalendarEventPO::getRemindMinutes, po.getRemindMinutes())
                .set(CalendarEventPO::getLocation, po.getLocation())
                .set(CalendarEventPO::getColor, po.getColor())
                .set(CalendarEventPO::getAllDay, po.getAllDay())
                .set(CalendarEventPO::getRecurrenceRule, po.getRecurrenceRule())
                .set(CalendarEventPO::getRichContent, po.getRichContent())
                .set(CalendarEventPO::getAttachJson, po.getAttachJson())
                .set(CalendarEventPO::getRecurrenceDetail, po.getRecurrenceDetail())
                .set(CalendarEventPO::getUpdateBy, po.getUpdateBy())
                .set(CalendarEventPO::getUpdateTime, po.getUpdateTime());
            eventMapper.update(null, wrapper);
        }
        CalendarEventPO saved = eventMapper.selectById(po.getId());
        return toDomain(saved != null ? saved : po);
    }

    @Override
    public void deleteById(String id) {
        eventMapper.deleteById(Long.valueOf(id));
    }

    @Override
    public int deleteByUserId(String userId) {
        var wrapper = new LambdaQueryWrapper<CalendarEventPO>()
            .eq(CalendarEventPO::getUserId, userId != null ? Long.valueOf(userId) : null);
        return eventMapper.delete(wrapper);
    }

    @Override
    public long countByUserId(String userId) {
        var wrapper = new LambdaQueryWrapper<CalendarEventPO>()
            .eq(CalendarEventPO::getUserId, userId != null ? Long.valueOf(userId) : null);
        return eventMapper.selectCount(wrapper);
    }

    @Override
    public long countByDateRange(String userId, String startDate, String endDate) {
        LocalDateTime start = LocalDateTime.parse(startDate + "T00:00:00");
        LocalDateTime end = LocalDateTime.parse(endDate + "T23:59:59");
        
        var wrapper = new LambdaQueryWrapper<CalendarEventPO>()
            .eq(CalendarEventPO::getUserId, userId != null ? Long.valueOf(userId) : null)
            .between(CalendarEventPO::getStartTime, start, end);
        return eventMapper.selectCount(wrapper);
    }

    @Override
    public int updateReminder(String id, Integer remindMinutes) {
        CalendarEventPO po = new CalendarEventPO();
        po.setId(Long.valueOf(id));
        po.setRemindMinutes(remindMinutes);
        po.setUpdateTime(LocalDateTime.now());
        int result = eventMapper.updateById(po);
        return result;
    }

    private CalendarEvent toDomain(CalendarEventPO po) {
        CalendarEvent event = new CalendarEvent();
        event.setId(po.getId());
        event.setUserId(po.getUserId());
        event.setTitle(po.getTitle());
        event.setContent(po.getContent());
        event.setStartTime(po.getStartTime());
        event.setEndTime(po.getEndTime());
        event.setEventType(po.getEventType());
        event.setRemindMinutes(po.getRemindMinutes());
        event.setLocation(po.getLocation());
        event.setColor(po.getColor());
        event.setAllDay(po.getAllDay());
        event.setRecurrenceRule(po.getRecurrenceRule());
        event.setRichContent(po.getRichContent());
        event.setAttachJson(po.getAttachJson());
        event.setRecurrenceDetail(po.getRecurrenceDetail());
        event.setSourceId(po.getSourceId());
        event.setSourceType(po.getSourceType());
        event.setCreateBy(po.getCreateBy());
        event.setCreateTime(po.getCreateTime());
        event.setUpdateBy(po.getUpdateBy());
        event.setUpdateTime(po.getUpdateTime());
        event.setDelFlag(po.getDelFlag());
        return event;
    }

    private CalendarEventPO toPO(CalendarEvent event) {
        CalendarEventPO po = new CalendarEventPO();
        if (event.getId() != null) {
            po.setId(event.getId());
        }
        po.setUserId(event.getUserId());
        po.setTitle(event.getTitle());
        po.setContent(event.getContent());
        po.setStartTime(event.getStartTime());
        po.setEndTime(event.getEndTime());
        po.setEventType(event.getEventType());
        po.setRemindMinutes(event.getRemindMinutes());
        po.setLocation(event.getLocation());
        po.setColor(event.getColor());
        po.setAllDay(event.getAllDay());
        po.setRecurrenceRule(event.getRecurrenceRule());
        po.setRichContent(event.getRichContent());
        po.setAttachJson(event.getAttachJson());
        po.setRecurrenceDetail(event.getRecurrenceDetail());
        po.setSourceId(event.getSourceId());
        po.setSourceType(event.getSourceType());
        po.setCreateBy(event.getCreateBy());
        po.setCreateTime(event.getCreateTime());
        po.setUpdateBy(event.getUpdateBy());
        po.setUpdateTime(event.getUpdateTime());
        po.setDelFlag(event.getDelFlag());
        return po;
    }
}
