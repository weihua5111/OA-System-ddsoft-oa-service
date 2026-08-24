package org.flowengine.admin.application.meeting.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会议列表VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议列表VO")
public class MeetingVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "会议ID")
    private String id;

    @Schema(description = "会议标题")
    private String title;

    @Schema(description = "会议类型")
    private String type;

    @Schema(description = "会议类型名称")
    private String typeName;

    @Schema(description = "会议状态")
    private String status;

    @Schema(description = "会议状态(中文)")
    private String statusText;

    @Schema(description = "开始时间")
    private LocalDateTime beginDate;

    @Schema(description = "结束时间")
    private LocalDateTime endDate;

    @Schema(description = "报名截止时间")
    private LocalDateTime deadline;

    @Schema(description = "会议内容")
    private String content;

    @Schema(description = "会议室ID")
    private String roomId;

    @Schema(description = "会议室名称")
    private String roomName;

    @Schema(description = "主持人ID")
    private Long hostUserId;

    @Schema(description = "主持人名称")
    private String hostUserName;

    @Schema(description = "主持人头像")
    private String hostUserAvatar;

    @Schema(description = "记录人ID")
    private Long logUserId;

    @Schema(description = "记录人名称")
    private String logUserName;

    @Schema(description = "发起人ID")
    private Long convenor;

    @Schema(description = "发起人名称")
    private String convenorName;

    @Schema(description = "参与人数")
    private Integer userCount;

    @Schema(description = "报名标识: 0-不参加, 1-参加")
    private String joinFlag;

    @Schema(description = "签到标识: 0-未签到, 1-已签到")
    private String signFlag;

    @Schema(description = "会议时长(分钟)")
    private Integer duration;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "创建人ID")
    private Long createById;

    @Schema(description = "创建人名称")
    private String createByName;
}
