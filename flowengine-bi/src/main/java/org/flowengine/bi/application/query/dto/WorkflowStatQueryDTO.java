package org.flowengine.bi.application.query.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工作流统计查询条件DTO
 * <p>
 * 封装工作流（流程）统计查询的动态筛选条件，用于 BI 层向业务 Mapper 传递过滤参数。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class WorkflowStatQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 流程定义ID（精确匹配） */
    private String processDefinitionId;

    /** 发起人ID */
    private String startUserId;

    /** 发起部门ID */
    private Long startDeptId;

    /** 开始时间（起） */
    private LocalDateTime startTimeFrom;

    /** 开始时间（止） */
    private LocalDateTime startTimeTo;

    /** 结束时间（起） */
    private LocalDateTime endTimeFrom;

    /** 结束时间（止） */
    private LocalDateTime endTimeTo;

    /** 流程状态: RUNNING/COMPLETED/CANCELLED */
    private String status;

    /** 是否包含已完成（默认包含） */
    private Boolean includeCompleted;

    /** 是否包含已取消（默认包含） */
    private Boolean includeCancelled;

    /** 时间维度: day/week/month/year（用于趋势查询） */
    private String timeType;

    /** 排名数量上限（默认20） */
    private Integer limit;

    /** 部门ID列表（IN查询） */
    private java.util.List<Long> deptIds;
}
