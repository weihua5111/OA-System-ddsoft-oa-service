package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OA项目里程碑PO
 */
@Data
@TableName("fe_oa_project_milestone")
public class OaProjectMilestonePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("project_id")
    private String projectId;

    @TableField("milestone_name")
    private String milestoneName;

    @TableField("description")
    private String description;

    @TableField("plan_date")
    private LocalDate planDate;

    @TableField("actual_date")
    private LocalDate actualDate;

    @TableField("status")
    private String status;

    @TableField("progress")
    private Integer progress;

    @TableField("sort")
    private Integer sort;

    @TableField("create_by")
    private String createBy;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_by")
    private String updateBy;

    @TableField("update_time")
    private LocalDateTime updateTime;

    @TableField("del_flag")
    private String delFlag;
}
