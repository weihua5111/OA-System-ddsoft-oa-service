package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程实例VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "流程实例响应对象")
public class ProcessInstanceVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "实例ID")
    private String instId;

    @Schema(description = "实例名称")
    private String name;

    @Schema(description = "实例编号")
    private String sn;

    @Schema(description = "发起人")
    private String starter;

    @Schema(description = "发起人名称")
    private String starterName;

    @Schema(description = "流程定义ID")
    private String procId;

    @Schema(description = "流程定义Key")
    private String procKey;

    @Schema(description = "流程定义名称")
    private String procName;

    @Schema(description = "流程状态: 0-已撤回, 1-进行中, 2-已完成, 3-已挂起")
    private Integer status;

    @Schema(description = "状态文本")
    private String statusText;

    @Schema(description = "挂起状态: 0-正常, 1-已挂起")
    private Integer holdUpStatus;

    @Schema(description = "超时状态: 0-正常, 1-已超时")
    private Integer timeOutStatus;

    @Schema(description = "紧急程度: 通用, 紧急, 加急")
    private String urgency;

    @Schema(description = "业务Key")
    private String businessKey;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "编号")
    private String num;

    @Schema(description = "当前步骤ID")
    private String currentStepId;

    @Schema(description = "当前步骤名称")
    private String currentStepName;

    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "流程名称")
    private String processName;

    /**
     * 无参构造函数
     */
    public ProcessInstanceVO() {
    }

    /**
     * 全参数构造函数（兼容原record用法）
     */
    public ProcessInstanceVO(String instId, String name, String sn, String starter, String starterName,
                             String procId, String procKey, String procName, Integer status,
                             Integer holdUpStatus, Integer timeOutStatus, String urgency,
                             String businessKey, String businessType, LocalDateTime startTime,
                             LocalDateTime endTime, LocalDateTime createTime) {
        this.instId = instId;
        this.name = name;
        this.sn = sn;
        this.starter = starter;
        this.starterName = starterName;
        this.procId = procId;
        this.procKey = procKey;
        this.procName = procName;
        this.status = status;
        this.holdUpStatus = holdUpStatus;
        this.timeOutStatus = timeOutStatus;
        this.urgency = urgency;
        this.businessKey = businessKey;
        this.businessType = businessType;
        this.startTime = startTime;
        this.endTime = endTime;
        this.createTime = createTime;
    }
}