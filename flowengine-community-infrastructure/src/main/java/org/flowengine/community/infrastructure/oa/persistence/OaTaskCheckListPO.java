package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA任务检查项PO
 */
@Data
@TableName("fe_oa_task_check_list")
public class OaTaskCheckListPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("task_id")
    private String taskId;

    @TableField("content")
    private String content;

    @TableField("is_done")
    private String isDone;

    @TableField("sort")
    private Integer sort;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}
