package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * OA项目汇报PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_project_report")
@KeySequence("fe_oa_project_report_seq")
public class FeOaProjectReportPO extends OaBasePO {

    @TableField("project_id")
    private String projectId;

    @TableField("stage_id")
    private String stageId;

    @TableField("task_id")
    private String taskId;

    @TableField("report_type")
    private String reportType;

    @TableField("report_content")
    private String reportContent;

    @TableField("report_date")
    private LocalDateTime reportDate;

    @TableField("submitter_id")
    private String submitterId;

    @TableField("submitter_name")
    private String submitterName;

    @TableField("status")
    private String status;
}
