package org.flowengine.community.infrastructure.oa.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.CalendarEventRepository;
import org.flowengine.community.domain.model.oa.calendar.CalendarEvent;
import org.flowengine.community.infrastructure.oa.persistence.CalendarEventPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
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

    private final BaseMapper<CalendarEventPO> eventMapper;

    @Override
    public Optional<CalendarEvent> findById(String id) {
        CalendarEventPO po = eventMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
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
            eventMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(String id) {
        eventMapper.deleteById(id);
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
