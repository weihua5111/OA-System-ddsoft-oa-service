package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OA项目PO
 */
@Data
@TableName("fe_oa_project")
public class FeOaProjectPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("project_no")
    private String projectNo;

    @TableField("name")
    private String name;

    @TableField("title")
    private String title;

    @TableField("type")
    private String type;

    @TableField("status")
    private String status;

    @TableField("begin_date")
    private LocalDateTime beginDate;

    @TableField("end_date")
    private LocalDateTime endDate;

    @TableField("label")
    private String label;

    @TableField("content")
    private String content;

    @TableField("cover")
    private String cover;

    @TableField("progress")
    private Integer progress;

    @TableField("color")
    private String color;

    @TableField("emergency")
    private String emergency;

    @TableField("stage_flag")
    private String stageFlag;

    @TableField("use_stage_id")
    private String useStageId;

    @TableField("child_project_flag")
    private String childProjectFlag;

    @TableField("child_task_flag")
    private String childTaskFlag;

    @TableField("comment_flag")
    private String commentFlag;

    @TableField("report_flag")
    private String reportFlag;

    @TableField("lock_flag")
    private String lockFlag;

    @TableField("total_time")
    private BigDecimal totalTime;

    @TableField("parent_id")
    private String parentId;

    @TableField("parent_stage_id")
    private String parentStageId;

    @TableField("leader_id")
    private String leaderId;

    @TableField("leader_name")
    private String leaderName;

    @TableField("leader_photo")
    private String leaderPhoto;

    @TableField("member_count")
    private Integer memberCount;

    @TableField("task_count")
    private Integer taskCount;

    @TableField("sort")
    private Integer sort;

    @TableField("project_target")
    private String projectTarget;

    @TableField("okr_target")
    private String okrTarget;

    @TableField("content_url")
    private String contentUrl;

    @TableField("app_content_url")
    private String appContentUrl;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String remark;
}
