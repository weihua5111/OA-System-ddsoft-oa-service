package org.flowengine.bi.application.query.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务统计查询条件DTO
 * <p>
 * 封装任务统计查询的动态筛选条件，用于 BI 层向业务 Mapper 传递过滤参数。
 * BI 层不直接查询业务表，而是通过此 DTO 约束查询范围。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TaskStatQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 任务状态（精确匹配） */
    private Integer status;

    /** 执行人ID */
    private Long executorId;

    /** 执行部门ID */
    private Long executorDeptId;

    /** 优先级 */
    private Integer priority;

    /** 计划开始时间（起） */
    private LocalDateTime planStartTimeFrom;

    /** 计划开始时间（止） */
    private LocalDateTime planStartTimeTo;

    /** 计划结束时间（起） */
    private LocalDateTime planEndTimeFrom;

    /** 计划结束时间（止） */
    private LocalDateTime planEndTimeTo;

    /** 创建时间（起） */
    private LocalDateTime createTimeFrom;

    /** 创建时间（止） */
    private LocalDateTime createTimeTo;

    /** 是否超期（true-仅超期，false-仅未超期，null-全部） */
    private Boolean overdue;

    /** 时间维度: day/week/month/year（用于趋势查询） */
    private String timeType;

    /** 排名数量上限（默认20） */
    private Integer limit;

    /** 是否仅返回已完成（默认false） */
    private Boolean completedOnly;

    /** 部门ID列表（IN查询） */
    private java.util.List<Long> deptIds;

    /** 用户ID列表（IN查询） */
    private java.util.List<Long> userIds;
}
