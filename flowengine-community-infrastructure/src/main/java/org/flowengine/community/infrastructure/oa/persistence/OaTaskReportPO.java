package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDate;

/**
 * OA任务报告PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_task_report")
@KeySequence("fe_oa_task_report_seq")
public class OaTaskReportPO extends OaBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableField("task_id")
    private String taskId;

    @TableField("report_type")
    private String reportType;

    @TableField("report_content")
    private String reportContent;

    @TableField("report_date")
    private LocalDate reportDate;

    @TableField("submitter_id")
    private String submitterId;

    @TableField("submitter_name")
    private String submitterName;

    @TableField("create_user_id")
    private String createUserId;

    @TableField("create_user_name")
    private String createUserName;

    @TableField("like_num")
    private Integer likeNum;

    @TableField("status")
    private String status;

    // Controller 别名方法
    private String taskStage;
    private java.time.LocalDateTime startDate;
    private java.time.LocalDateTime endDate;
    private String progressType;
    private String help;
    private String problems;
    private String photo;

    public String getTaskStage() { return taskStage; }
    public void setTaskStage(String taskStage) { this.taskStage = taskStage; }
    public java.time.LocalDateTime getStartDate() { return startDate; }
    public void setStartDate(java.time.LocalDateTime startDate) { this.startDate = startDate; }
    public java.time.LocalDateTime getEndDate() { return endDate; }
    public void setEndDate(java.time.LocalDateTime endDate) { this.endDate = endDate; }
    public String getProgressType() { return progressType; }
    public void setProgressType(String progressType) { this.progressType = progressType; }
    public String getHelp() { return help; }
    public void setHelp(String help) { this.help = help; }
    public String getProblems() { return problems; }
    public void setProblems(String problems) { this.problems = problems; }
    public String getPhoto() { return photo; }
    public void setPhoto(String photo) { this.photo = photo; }

    // Controller 需要的别名方法 - content 和 attachments
    public String getContent() { return this.reportContent; }
    public void setContent(String content) { this.reportContent = content; }

    private String attachments;
    public String getAttachments() { return attachments; }
    public void setAttachments(String attachments) { this.attachments = attachments; }
}
