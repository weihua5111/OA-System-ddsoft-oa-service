package org.flowengine.community.application.oa.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会议纪要视图对象
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "会议纪要视图对象")
public class MeetingMinutesVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "纪要ID")
    private String id;

    @Schema(description = "会议ID")
    private String meetingId;

    @Schema(description = "会议标题（JOIN）")
    private String meetingTitle;

    @Schema(description = "会议时间（JOIN）")
    private LocalDateTime meetingTime;

    @Schema(description = "会议室名称（JOIN）")
    private String roomName;

    @Schema(description = "主持人（JOIN）")
    private String hostUserName;

    @Schema(description = "纪要标题")
    private String minutesTitle;

    @Schema(description = "纪要内容")
    private String minutesContent;

    @Schema(description = "参与人ID列表")
    private String attenderIds;

    @Schema(description = "参与人名称列表")
    private String attenderNames;

    @Schema(description = "会议纪要文件(JSON)")
    private String minutesFile;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "备注")
    private String memo;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}