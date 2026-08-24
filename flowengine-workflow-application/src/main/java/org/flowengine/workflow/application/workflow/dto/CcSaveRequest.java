package org.flowengine.workflow.application.workflow.dto;

/**
 * CC保存请求
 */
public record CcSaveRequest(
    String instanceId,
    String userId,
    String stepId,
    String stepName,
    String taskId,
    String opinion,
    java.util.List<String> ccUserIds
) {}
