package org.flowengine.workflow.application.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 操作日志VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperateLogVO {

    /** 日志ID */
    private Long id;

    /** 日志唯一标识 */
    private String logId;

    /** 流程实例ID */
    private String processInstanceId;

    /** 步骤实例ID */
    private String stepInstanceId;

    /** 任务ID */
    private String taskId;

    /** 操作人ID */
    private String operator;

    /** 操作人名称 */
    private String operatorName;

    /** 操作类型 */
    private String operateType;

    /** 操作内容 */
    private String operateContent;

    /** 动作 */
    private String action;

    /** 审批意见 */
    private String comment;

    /** 审批结果 */
    private String approvalResult;

    /** 操作前状态 */
    private String beforeStatus;

    /** 操作后状态 */
    private String afterStatus;

    /** 操作时间 */
    private LocalDateTime operateTime;

    /** IP地址 */
    private String ipAddress;

    /** 用户代理 */
    private String userAgent;

    /** 扩展数据（JSON 序列化，存表单/附件/人员变化详情） */
    private String extraData;
}
