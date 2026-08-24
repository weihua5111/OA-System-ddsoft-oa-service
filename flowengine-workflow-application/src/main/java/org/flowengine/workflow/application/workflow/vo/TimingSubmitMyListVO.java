package org.flowengine.workflow.application.workflow.vo;

import java.time.LocalDateTime;

/**
 * 定时提交我的列表VO
 */
public record TimingSubmitMyListVO(
    String instanceId,
    String instanceName,
    String submitTime,
    String status,
    String createTime
) {}
