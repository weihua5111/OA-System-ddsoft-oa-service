package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 任务统计DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TaskCountDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 待办任务数 */
    private Integer todoCount;

    /** 进行中任务数 */
    private Integer ongoingCount;

    /** 已完成任务数 */
    private Integer completedCount;

    /** 逾期任务数 */
    private Integer overdueCount;

    /** 总任务数 */
    private Integer totalCount;

    /** 我负责的任务数 */
    private Integer myTaskCount;

    /** 我参与的任务数 */
    private Integer myParticipateCount;
}
