package org.flowengine.workflow.domain.model.user;

/**
 * 20261126-chenweihua 步骤签字人行（读侧轻量投影）。
 * 为什么新建：步骤跳过/条件用户需要按 instId+stepId 读签字人的
 * userId/userType/dealStatus，而仓储端口不能外泄 infrastructure 的 PO，
 * 故用最小 record 承载，避免为几个字段引入完整领域聚合。
 */
public record StepSignUserRow(String userId, Integer userType, Integer dealStatus, String taskId) {
}