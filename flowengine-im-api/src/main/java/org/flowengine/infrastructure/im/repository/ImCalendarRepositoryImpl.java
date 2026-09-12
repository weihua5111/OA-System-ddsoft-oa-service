package org.flowengine.infrastructure.im.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImCalendar;
import org.flowengine.im.domain.repository.ImCalendarRepository;
import org.flowengine.im.infrastructure.mapper.ImCalendarMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * IM 日历仓储（PostgreSQL / MyBatis）
 */
@Repository
@RequiredArgsConstructor
public class ImCalendarRepositoryImpl implements ImCalendarRepository {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ImCalendarMapper calendarMapper;

    @Override
    public Optional<ImCalendar> findById(String id) {
        Long key = parseId(id);
        if (key == null) return Optional.empty();
        return Optional.ofNullable(calendarMapper.selectCalendarById(key));
    }

    @Override
    public List<ImCalendar> findByUserId(Long userId) {
        if (userId == null) return Collections.emptyList();
        return calendarMapper.selectByUserId(userId);
    }

    @Override
    public List<ImCalendar> findAll() {
        return calendarMapper.selectAllActive();
    }

    @Override
    public ImCalendar save(ImCalendar calendar) {
        if (calendar.getId() == null) {
            calendarMapper.insertCalendar(calendar);
        } else {
            calendarMapper.updateCalendar(calendar);
        }
        return calendar;
    }

    @Override
    public void deleteById(String id) {
        Long key = parseId(id);
        if (key != null) {
            calendarMapper.softDeleteById(key);
        }
    }

    @Override
    public void resize(String id, Integer startHour, Integer endHour) {
        updateHours(id, startHour, endHour);
    }

    @Override
    public void drag(String id, Integer startHour, Integer endHour) {
        updateHours(id, startHour, endHour);
    }

    private void updateHours(String id, Integer startHour, Integer endHour) {
        Long key = parseId(id);
        if (key == null || startHour == null || endHour == null) return;
        LocalDate day = LocalDate.now();
        String start = LocalDateTime.of(day, LocalTime.of(Math.max(0, Math.min(23, startHour)), 0)).format(FMT);
        String end = LocalDateTime.of(day, LocalTime.of(Math.max(0, Math.min(23, endHour)), 0)).format(FMT);
        calendarMapper.updateTimeRange(key, start, end);
    }

    private static Long parseId(String id) {
        if (id == null || id.isBlank()) return null;
        try {
            return Long.parseLong(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
