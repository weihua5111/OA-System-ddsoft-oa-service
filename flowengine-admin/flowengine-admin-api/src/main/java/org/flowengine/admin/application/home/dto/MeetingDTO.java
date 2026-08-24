package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 会议DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "会议DTO")
public class MeetingDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "会议ID")
    private Long id;

    @Schema(description = "会议标题")
    private String title;

    @Schema(description = "会议内容")
    private String content;

    @Schema(description = "会议类型: 1-普通会议, 2-视频会议, 3-语音会议")
    private Integer meetingType;

    @Schema(description = "会议类型名称")
    private String meetingTypeName;

    @Schema(description = "开始时间")
    private String startTime;

    @Schema(description = "结束时间")
    private String endTime;

    @Schema(description = "会议时长(分钟)")
    private Integer duration;

    @Schema(description = "会议地点")
    private String location;

    @Schema(description = "会议链接")
    private String meetingUrl;

    @Schema(description = "主持人ID")
    private Long hostId;

    @Schema(description = "主持人名称")
    private String hostName;

    @Schema(description = "组织者ID")
    private Long organizerId;

    @Schema(description = "组织者名称")
    private String organizerName;

    @Schema(description = "参会人员ID列表")
    private List<Long> participantIds;

    @Schema(description = "参会人员名称")
    private String participantNames;

    @Schema(description = "参会人数")
    private Integer participantCount;

    @Schema(description = "是否提醒: 0-否, 1-是")
    private String isRemind;

    @Schema(description = "提醒时间(分钟)")
    private Integer remindMinutes;

    @Schema(description = "会议状态: 0-待开始, 1-进行中, 2-已结束, 3-已取消")
    private Integer status;

    @Schema(description = "会议状态名称")
    private String statusName;

    @Schema(description = "会议纪要")
    private String minutes;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "附件列表")
    private String attachments;
}
