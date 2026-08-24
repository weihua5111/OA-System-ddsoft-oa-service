package org.flowengine.service.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单日志视图对象
 */
@Data
public class WorkOrderLogVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 日志ID */
    private Long id;

    /** 工单ID */
    private Long orderId;

    /** 操作动作 */
    private String action;

    /** 变更前状态 */
    private Integer beforeState;

    /** 变更前状态名称 */
    private String beforeStateName;

    /** 变更后状态 */
    private Integer afterState;

    /** 变更后状态名称 */
    private String afterStateName;

    /** 操作人ID */
    private Long operatorId;

    /** 操作人名称 */
    private String operatorName;

    /** 操作人类型 */
    private String operatorType;

    /** 日志内容 */
    private String content;

    /** 创建时间 */
    private LocalDateTime createTime;
}
