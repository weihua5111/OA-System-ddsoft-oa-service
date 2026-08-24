package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * BI工作流任务视图对象
 * <p>
 * 与业务模块解耦的聚合视图，仅包含BI展示所需的字段
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class BiWorkflowTaskVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 工作流任务ID */
    private String taskId;

    /** 流程实例ID */
    private String processInstanceId;

    /** 流程定义ID */
    private String processDefinitionId;

    /** 流程名称 */
    private String processName;

    /** 当前节点名称 */
    private String taskName;

    /** 当前节点Key */
    private String taskKey;

    /** 办理人ID */
    private Long assigneeId;

    /** 办理人名称 */
    private String assigneeName;

    /** 发起人ID */
    private Long starterId;

    /** 发起人名称 */
    private String starterName;

    /** 发起人部门ID */
    private Long starterDeptId;

    /** 发起人部门名称 */
    private String starterDeptName;

    /** 任务开始时间 */
    private String startTime;

    /** 任务结束时间 */
    private String endTime;

    /** 处理时长(小时) */
    private BigDecimal duration;

    /** 任务状态: ACTIVE-进行中 COMPLETED-已完成 CANCELLED-已取消 */
    private String status;

    /** 状态描述 */
    private String statusText;

    /** 优先级 */
    private String priority;

    /** 表单数据JSON */
    private String formData;

    /** 是否超期 */
    private Boolean overdue;

    /** 超期天数 */
    private Integer overdueDays;

    /** 关联业务ID */
    private String businessKey;

    /** 关联业务类型 */
    private String businessType;

    /** 审批意见 */
    private String comment;
}
