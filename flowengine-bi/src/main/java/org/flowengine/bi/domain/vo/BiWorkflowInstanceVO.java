package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * BI工作流实例视图对象
 * <p>
 * 与业务模块解耦的聚合视图，仅包含BI展示所需的字段
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class BiWorkflowInstanceVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 流程实例ID */
    private String instanceId;

    /** 流程定义ID */
    private String processDefinitionId;

    /** 流程名称 */
    private String processName;

    /** 流程版本 */
    private Integer version;

    /** 发起人ID */
    private Long starterId;

    /** 发起人名称 */
    private String starterName;

    /** 发起人部门ID */
    private Long starterDeptId;

    /** 发起人部门名称 */
    private String starterDeptName;

    /** 发起时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 处理时长(小时) */
    private BigDecimal duration;

    /** 实例状态: RUNNING-运行中 COMPLETED-已完成 CANCELLED-已取消 SUSPENDED-已挂起 */
    private String status;

    /** 状态描述 */
    private String statusText;

    /** 删除原因 */
    private String deleteReason;

    /** 关联业务ID */
    private String businessKey;

    /** 关联业务类型 */
    private String businessType;

    /** 当前节点数 */
    private Integer currentNodeCount;

    /** 已完成节点数 */
    private Integer completedNodeCount;

    /** 任务总数 */
    private Integer taskCount;

    /** 已完成任务数 */
    private Integer completedTaskCount;

    /** 是否超期 */
    private Boolean overdue;

    /** 超期天数 */
    private Integer overdueDays;

    /** 平均节点处理时长(小时) */
    private BigDecimal avgNodeDuration;
}
