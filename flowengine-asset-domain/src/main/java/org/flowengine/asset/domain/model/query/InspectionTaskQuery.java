package org.flowengine.asset.domain.model.query;

/** 列表条件；record 只做入参，避免查询对象被写操作复用。 */
public record InspectionTaskQuery(String keyword, String status, Long assigneeId, Long planId) {
}
