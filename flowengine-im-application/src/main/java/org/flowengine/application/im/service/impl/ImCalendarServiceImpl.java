package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImCalendarService;
import org.flowengine.im.domain.model.entity.ImCalendar;
import org.flowengine.im.domain.repository.ImCalendarRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * IM日历/日程服务实现
 * <p>
 * DDD Application Layer:
 * - Delegates to domain repository
 * - Transaction management
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImCalendarServiceImpl implements ImCalendarService {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final ImCalendarRepository calendarRepository;

    @Override
    public List<ImCalendar> listAll() {
        log.info("[Calendar] List all calendars");
        return calendarRepository.findAll();
    }

    @Override
    public List<ImCalendar> listByUserId(Long userId) {
        log.info("[Calendar] List calendars for userId={}", userId);
        return calendarRepository.findByUserId(userId);
    }

    @Override
    public ImCalendar getById(Long id) {
        log.info("[Calendar] Get calendar by id={}", id);
        return calendarRepository.findById(String.valueOf(id)).orElse(null);
    }

    @Override
    public void save(ImCalendar calendar) {
        log.info("[Calendar] Save calendar: title={}", calendar.getTitle());
        if (calendar.getId() == null) {
            calendar.setCreateTime(LocalDateTime.now());
        }
        calendar.setUpdateTime(LocalDateTime.now());
        calendarRepository.save(calendar);
    }

    @Override
    public void deleteById(Long id) {
        log.info("[Calendar] Delete calendar id={}", id);
        calendarRepository.deleteById(String.valueOf(id));
    }

    @Override
    public void resize(Long id, String startTime, String endTime) {
        log.info("[Calendar] Resize calendar id={}, startTime={}, endTime={}", id, startTime, endTime);
        ImCalendar calendar = calendarRepository.findById(String.valueOf(id)).orElse(null);
        if (calendar != null) {
            calendar.setStartTime(startTime);
            calendar.setEndTime(endTime);
            calendar.setUpdateTime(LocalDateTime.now());
            calendarRepository.save(calendar);
        }
    }

    @Override
    public void drag(Long id, String startTime, String endTime) {
        log.info("[Calendar] Drag calendar id={}, startTime={}, endTime={}", id, startTime, endTime);
        ImCalendar calendar = calendarRepository.findById(String.valueOf(id)).orElse(null);
        if (calendar != null) {
            calendar.setStartTime(startTime);
            calendar.setEndTime(endTime);
            calendar.setUpdateTime(LocalDateTime.now());
            calendarRepository.save(calendar);
        }
    }
}
