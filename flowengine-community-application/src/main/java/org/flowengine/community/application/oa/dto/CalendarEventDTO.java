package org.flowengine.community.application.oa.dto;

import java.util.Map;

/**
 * 日历事件DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record CalendarEventDTO(
    String id,
    String title,
    String type,
    String startDate,
    String endDate,
    String color,
    Map<String, Object> data
) {
}
