package org.flowengine.community.application.oa.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.community.domain.model.oa.calendar.CalendarEvent;
import org.flowengine.community.domain.repository.oa.CalendarEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 个人日历日程应用服务（领域写入口）。
 *
 * <p>AI 能力 {@code calendar.event.create} 原先直写 {@code fe_oa_calendar_event}，
 * 按 ADR-002 收敛为经领域应用服务写入；复用 {@link CalendarEventRepository} 仓储端口，
 * 租户隔离由全局 TenantLineInnerInterceptor 与入口租户守卫共同保证。
 */
@Service
@RequiredArgsConstructor
public class OaCalendarEventApplicationService {

    private static final String TYPE_PERSONAL = "personal";

    private final CalendarEventRepository calendarEventRepository;

    /**
     * 以员工本人身份创建一条个人日程。
     *
     * <p>语义对齐原能力：标题必填不超过 200 字；开始时间必填；结束时间可空，传了须晚于开始时间；
     * 内容不超过 5000 字、地点不超过 200 字；eventType 固定 personal；allDay 默认 false。
     */
    @Transactional(rollbackFor = Exception.class)
    public CalendarEvent createPersonalEvent(String tenantId, Long userId, String title,
                                             LocalDateTime startTime, LocalDateTime endTime,
                                             String content, String location, boolean allDay) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "OaCalendarEventApplicationService.createPersonalEvent");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
        String titleText = title == null ? "" : title.trim();
        if (titleText.isEmpty()) {
            throw new ServiceException("日程标题不能为空");
        }
        if (titleText.length() > 200) {
            throw new ServiceException("title 长度不能超过 200");
        }
        if (startTime == null) {
            throw new ServiceException("开始时间不能为空");
        }
        if (endTime != null && !endTime.isAfter(startTime)) {
            throw new ServiceException("endTime 必须晚于 startTime");
        }
        String contentText = content == null ? "" : content.trim();
        if (contentText.length() > 5000) {
            throw new ServiceException("content 长度不能超过 5000");
        }
        String locationText = location == null ? "" : location.trim();
        if (locationText.length() > 200) {
            throw new ServiceException("location 长度不能超过 200");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = String.valueOf(userId);
        CalendarEvent event = CalendarEvent.create(userId, titleText, startTime, endTime, TYPE_PERSONAL);
        event.setContent(contentText);
        event.setLocation(locationText);
        event.setAllDay(allDay);
        event.setDelFlag("0");
        event.setCreateBy(operator);
        event.setCreateTime(now);
        event.setUpdateBy(operator);
        event.setUpdateTime(now);
        return calendarEventRepository.save(event);
    }
}
