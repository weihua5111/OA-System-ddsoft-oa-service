package org.flowengine.meeting.domain.model.meeting.query;

/**
 * 会议室分页筛选条件。
 */
public record RoomQuery(String building, String floor, String status, String keyword, Integer capacityMin) {
}
