package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 任务完成历史 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "任务完成历史DTO")
public class OaTaskFinishDTO {

    @Schema(description = "完成记录ID")
    private String id;

    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "完成时间")
    private LocalDateTime finishTime;

    @Schema(description = "完成用户ID")
    private String finishUserId;

    @Schema(description = "完成用户名称")
    private String finishUserName;

    @Schema(description = "完成说明")
    private String finishContent;

    @Schema(description = "提交用户ID")
    private String userId;

    @Schema(description = "提交用户名称")
    private String userName;

    @Schema(description = "提交用户头像")
    private String userPhoto;

    @Schema(description = "部门ID")
    private String deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "岗位ID")
    private String positionId;

    @Schema(description = "岗位名称")
    private String positionName;

    @Schema(description = "状态: 0-待审核 1-已通过 2-已驳回")
    private String status;

    @Schema(description = "审批评价")
    private String auditContent;

    @Schema(description = "效率评分")
    private String effPoint;

    @Schema(description = "质量评分")
    private String qltyPoint;

    @Schema(description = "总评分")
    private String totalPoint;

    @Schema(description = "审批人ID")
    private String auditUserId;

    @Schema(description = "审批人名称")
    private String auditUserName;

    @Schema(description = "审批时间")
    private LocalDateTime auditDate;

    @Schema(description = "位置信息(JSON)")
    private String locInfos;

    @Schema(description = "经度")
    private String lng;

    @Schema(description = "纬度")
    private String lat;

    @Schema(description = "位置地点名称")
    private String locTitle;

    @Schema(description = "位置地点详情")
    private String locDetail;

    @Schema(description = "附件列表(JSON)")
    private String attachments;
}
