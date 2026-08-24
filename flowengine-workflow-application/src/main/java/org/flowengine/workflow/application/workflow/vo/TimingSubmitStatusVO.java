package org.flowengine.workflow.application.workflow.vo;

import java.time.LocalDateTime;

/**
 * 定时提交状态VO
 */
public record TimingSubmitStatusVO(
    Long id,
    String instanceId,
    String taskId,
    String stepId,
    String stepName,
    LocalDateTime submitTime,
    String status,
    String remark,
    int submitType,
    LocalDateTime createTime,
    LocalDateTime executeTime,
    String errorMsg
) {}
