package org.flowengine.meeting.domain.model.meeting.query;

/**
 * 我的预定分页筛选条件。
 */
public record ReservationQuery(String status, Long ownerId) {
}
