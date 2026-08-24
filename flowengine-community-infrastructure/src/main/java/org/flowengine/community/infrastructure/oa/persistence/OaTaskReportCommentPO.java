package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * OA任务汇报评论PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_task_report_comment")
@KeySequence("fe_oa_task_report_comment_seq")
public class OaTaskReportCommentPO extends OaBasePO {

    @TableField("report_id")
    private String reportId;

    @TableField("parent_id")
    private String parentId;

    @TableField("user_id")
    private String userId;

    @TableField("user_name")
    private String userName;

    @TableField("content")
    private String content;
}
