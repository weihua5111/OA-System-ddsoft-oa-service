package org.flowengine.application.im.service;

import org.flowengine.im.domain.model.entity.ImCalendar;

import java.util.List;

/**
 * IM日历/日程服务接口
 * <p>
 * DDD Application Layer:
 * - Orchestrates calendar operations
 * - Transaction boundaries
 *
 * @author ChenWeihua
 */
public interface ImCalendarService {

    List<ImCalendar> listAll();

    List<ImCalendar> listByUserId(Long userId);

    ImCalendar getById(Long id);

    void save(ImCalendar calendar);

    void deleteById(Long id);

    void resize(Long id, String startTime, String endTime);

    void drag(Long id, String startTime, String endTime);
}
