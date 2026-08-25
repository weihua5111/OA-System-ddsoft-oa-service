package org.flowengine.service.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 工单日志实体
 */
@Data
@TableName("service_work_order_log")
public class WorkOrderLog {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private Long id;

    /** 工单ID */
    private Long orderId;

    /** 操作动作 (创建/分配/回复/状态变更/关闭等) */
    private String action;

    /** 变更前状态 */
    private Integer beforeState;

    /** 变更后状态 */
    private Integer afterState;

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

    public static final String ACTION_CREATE = "创建";
    public static final String ACTION_ASSIGN = "分配";
    public static final String ACTION_REPLY = "回复";
    public static final String ACTION_STATE_CHANGE = "状态变更";
    public static final String ACTION_CLOSE = "关闭";
    public static final String ACTION_UPDATE = "更新";
    public static final String ACTION_CANCEL = "撤销";
}
