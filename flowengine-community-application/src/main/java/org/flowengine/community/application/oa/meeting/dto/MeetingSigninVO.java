package org.flowengine.community.application.oa.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会议签到视图对象
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "会议签到视图对象")
public class MeetingSigninVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "签到ID")
    private String id;

    @Schema(description = "会议ID")
    private String meetingId;

    @Schema(description = "会议标题（JOIN）")
    private String meetingTitle;

    @Schema(description = "会议室名称（JOIN）")
    private String roomName;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "用户部门")
    private String userDept;

    @Schema(description = "签到时间")
    private LocalDateTime signInTime;

    @Schema(description = "签到方式: qrcode-二维码 gps-定位 manual-手动")
    private String signInType;

    @Schema(description = "签到状态: 0-未签到 1-已签到")
    private String status;

    @Schema(description = "备注")
    private String memo;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}