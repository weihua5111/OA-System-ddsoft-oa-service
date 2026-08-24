package org.flowengine.oaproject.task.application.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA任务汇报VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskReportVO(
    Long id,
    Long taskId,
    Long userId,
    String userName,
    String progress,
    String workContent,
    String problem,
    String nextPlan,
    Integer workHour,
    LocalDateTime reportDate,
    LocalDateTime createTime
) implements Serializable {
}
