package org.flowengine.admin.application.meeting.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会议参与人VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议参与人VO")
public class MeetingPersonVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID")
    private String id;

    @Schema(description = "会议ID")
    private String meetingId;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "用户头像")
    private String userAvatar;

    @Schema(description = "用户昵称")
    private String nickName;

    @Schema(description = "类型: 1-参与, 2-请假")
    private String type;

    @Schema(description = "报名标识: 0-不参加, 1-参加")
    private String joinFlag;

    @Schema(description = "签到标识: 0-未签到, 1-已签到")
    private String signFlag;

    @Schema(description = "签到时间")
    private LocalDateTime signDate;

    @Schema(description = "是否已读: 0-未读, 1-已读")
    private Integer readFlag;

    @Schema(description = "备注")
    private String memo;
}
