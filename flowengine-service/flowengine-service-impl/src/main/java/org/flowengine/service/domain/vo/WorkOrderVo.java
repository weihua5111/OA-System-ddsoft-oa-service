package org.flowengine.service.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.flowengine.service.domain.entity.WorkOrder;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 工单视图对象
 */
@Data
@AutoMapper(target = WorkOrder.class)
public class WorkOrderVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 工单ID */
    private Long id;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 类型 */
    private String type;

    /** 类型名称 */
    private String typeName;

    /** 优先级 */
    private Integer priority;

    /** 优先级名称 */
    private String priorityName;

    /** 状态 */
    private Integer state;

    /** 状态名称 */
    private String stateName;

    /** 期望完成时间 */
    private LocalDateTime expectTime;

    /** 处理人ID */
    private Long handleUserId;

    /** 处理人名称 */
    private String handleUserName;

    /** 处理时间 */
    private LocalDateTime handleTime;

    /** 来源 */
    private Integer source;

    /** 来源名称 */
    private String sourceName;

    /** 工单编号 */
    private String orderNo;

    /** 提交用户ID */
    private Long userId;

    /** 提交用户名称 */
    private String userName;

    /** 提交用户电话 */
    private String userPhone;

    /** 提交用户邮箱 */
    private String userEmail;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;

    /** 回复列表 */
    private List<WorkOrderReplyVo> replyList;

    /** 日志列表 */
    private List<WorkOrderLogVo> logList;
}
