package org.flowengine.asset.domain.model.query;

/** 列表查询条件；与 M1 一致用 record，避免查询对象被写操作复用。 */
public record MaintPlanQuery(String keyword, String status, String triggerType) {
}
