package org.flowengine.infrastructure.im.repository;

import org.flowengine.im.domain.model.entity.ImCalendar;
import org.flowengine.im.domain.repository.ImCalendarRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ImCalendarRepository in-memory implementation
 */
@org.springframework.stereotype.Repository
public class ImCalendarRepositoryImpl implements ImCalendarRepository {

    private final Map<Long, ImCalendar> store = new ConcurrentHashMap<>();

    @Override
    public Optional<ImCalendar> findById(String id) {
        try {
            Long key = Long.parseLong(id);
            return Optional.ofNullable(store.get(key));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<ImCalendar> findByUserId(Long userId) {
        return store.values().stream()
                .filter(c -> userId.equals(c.getUserId()))
                .toList();
    }

    @Override
    public List<ImCalendar> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public ImCalendar save(ImCalendar calendar) {
        if (calendar.getId() == null) {
            calendar.setId(System.currentTimeMillis());
        }
        store.put(calendar.getId(), calendar);
        return calendar;
    }

    @Override
    public void deleteById(String id) {
        try {
            store.remove(Long.parseLong(id));
        } catch (NumberFormatException ignored) {
        }
    }

    @Override
    public void resize(String id, Integer startHour, Integer endHour) {
        findById(id).ifPresent(c -> {
            c.setStartTime(LocalDateTime.now().withHour(startHour).withMinute(0));
            c.setEndTime(LocalDateTime.now().withHour(endHour).withMinute(0));
        });
    }

    @Override
    public void drag(String id, Integer startHour, Integer endHour) {
        findById(id).ifPresent(c -> {
            c.setStartTime(LocalDateTime.now().withHour(startHour).withMinute(0));
            c.setEndTime(LocalDateTime.now().withHour(endHour).withMinute(0));
        });
    }
}
