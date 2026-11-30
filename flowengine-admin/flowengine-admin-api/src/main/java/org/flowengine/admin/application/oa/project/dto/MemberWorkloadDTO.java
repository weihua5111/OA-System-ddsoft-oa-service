package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 成员工作量DTO
 *
 */
@Data
public class MemberWorkloadDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 任务数量 */
    private Integer taskCount;

    /** 已完成任务数量 */
    private Integer completedCount;

    /** 逾期任务数量 */
    private Integer overdueCount;

    /** 完成率 */
    private Double completionRate;
}
