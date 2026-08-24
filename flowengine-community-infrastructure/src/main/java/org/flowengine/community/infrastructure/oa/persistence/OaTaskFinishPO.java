package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OA任务完成记录PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_task_finish")
@KeySequence("fe_oa_task_finish_seq")
public class OaTaskFinishPO extends OaBasePO {

    @TableField("task_id")
    private String taskId;

    @TableField("finish_time")
    private LocalDateTime finishTime;

    @TableField("finish_user_id")
    private String finishUserId;

    @TableField("finish_user_name")
    private String finishUserName;

    @TableField("finish_content")
    private String finishContent;

    @TableField("user_id")
    private String userId;

    @TableField("user_name")
    private String userName;

    @TableField("user_photo")
    private String userPhoto;

    @TableField("dept_id")
    private String deptId;

    @TableField("dept_name")
    private String deptName;

    @TableField("position_id")
    private String positionId;

    @TableField("position_name")
    private String positionName;

    @TableField("status")
    private String status;

    @TableField("audit_content")
    private String auditContent;

    @TableField("eff_point")
    private String effPoint;

    @TableField("qlty_point")
    private String qltyPoint;

    @TableField("total_point")
    private String totalPoint;

    @TableField("audit_user_id")
    private String auditUserId;

    @TableField("audit_user_name")
    private String auditUserName;

    @TableField("audit_date")
    private LocalDateTime auditDate;

    // Controller 别名方法
    private String isFinish;
    private String content;

    public String getIsFinish() { return isFinish; }
    public void setIsFinish(String isFinish) { this.isFinish = isFinish; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    // Controller 需要的额外字段
    private String locInfos;
    private String lng;
    private String lat;
    private String locTitle;
    private String locDetail;
    private String attachments;

    public String getLocInfos() { return locInfos; }
    public void setLocInfos(String locInfos) { this.locInfos = locInfos; }
    public String getLng() { return lng; }
    public void setLng(String lng) { this.lng = lng; }
    public String getLat() { return lat; }
    public void setLat(String lat) { this.lat = lat; }
    public String getLocTitle() { return locTitle; }
    public void setLocTitle(String locTitle) { this.locTitle = locTitle; }
    public String getLocDetail() { return locDetail; }
    public void setLocDetail(String locDetail) { this.locDetail = locDetail; }
    public String getAttachments() { return attachments; }
    public void setAttachments(String attachments) { this.attachments = attachments; }
}
