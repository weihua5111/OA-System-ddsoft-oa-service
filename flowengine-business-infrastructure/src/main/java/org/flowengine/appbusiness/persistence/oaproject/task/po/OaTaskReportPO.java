package org.flowengine.appbusiness.persistence.oaproject.task.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA任务汇报持久化实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_task_report")
public class OaTaskReportPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private Long createBy;
    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;
    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 汇报ID */
    private Long id;

    /** 任务ID */
    private Long taskId;

    /** 任务标题 */
    private String taskTitle;

    /** 汇报内容 */
    private String content;

    /** 工作时长(小时) */
    private Integer workHour;

    /** 汇报人ID */
    private Long reporterId;

    /** 汇报人名称 */
    private String reporterName;

    /** 租户ID */
    private Long tenantId;

    /** 备注 */
    private String remark;

    /** 删除标志 */
    @TableLogic
    private String delFlag;
}
