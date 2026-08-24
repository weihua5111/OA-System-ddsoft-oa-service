package org.flowengine.oaproject.task.infrastructure.persistence;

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

    @TableField(fill = FieldFill.INSERT)
    private Long createBy;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private Long id;
    private Long taskId;
    private String taskTitle;
    private Long reporterId;
    private String reporterName;
    private String content;
    private Integer workHour;
    private LocalDateTime reportDate;
    private Integer likeNum;
    private String delFlag;
    private Long tenantId;
}
