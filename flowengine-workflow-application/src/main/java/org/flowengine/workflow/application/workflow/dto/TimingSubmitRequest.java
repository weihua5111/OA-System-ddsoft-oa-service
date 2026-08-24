package org.flowengine.workflow.application.workflow.dto;

import java.time.LocalDateTime;

/**
 * 定时提交请求
 */
public record TimingSubmitRequest(
    String userId,
    String stepId,
    String taskId,
    LocalDateTime timingSubmitTime,
    String opinion
) {}
