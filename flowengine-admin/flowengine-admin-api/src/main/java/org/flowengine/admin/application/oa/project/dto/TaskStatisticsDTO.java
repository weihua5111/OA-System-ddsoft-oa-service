package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 任务统计详情DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TaskStatisticsDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 总任务数 */
    private Integer totalTasks;

    /** 已完成 */
    private Integer completedTasks;

    /** 进行中 */
    private Integer ongoingTasks;

    /** 未开始 */
    private Integer notStartedTasks;

    /** 已延期 */
    private Integer overdueTasks;

    /** 按时完成率 */
    private Double onTimeCompletionRate;

    /** 平均完成时间(天) */
    private Double avgCompletionDays;
}
