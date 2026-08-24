package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OA项目阶段PO
 */
@Data
@TableName("fe_oa_project_stage")
public class FeOaProjectStagePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("project_id")
    private String projectId;

    @TableField("parent_stage_id")
    private String parentStageId;

    @TableField("stage_name")
    private String stageName;

    @TableField("description")
    private String description;

    @TableField("manager_id")
    private String managerId;

    @TableField("manager_name")
    private String managerName;

    @TableField("work_hour")
    private BigDecimal workHour;

    @TableField("begin_date")
    private LocalDateTime beginDate;

    @com.fasterxml.jackson.annotation.JsonIgnore
    public LocalDateTime getStartDate() {
        return this.beginDate;
    }

    public void setStartDate(LocalDateTime startDate) {
        this.beginDate = startDate;
    }

    @TableField("end_date")
    private LocalDateTime endDate;

    @TableField("progress")
    private Integer progress;

    @TableField("status")
    private String status;

    @TableField("sort")
    private Integer sort;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}
