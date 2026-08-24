package org.flowengine.admin.application.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 会议报名DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议报名DTO")
public class MeetingSignupDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "会议ID")
    private String meetingId;

    @Schema(description = "备注")
    private String memo;

    @Schema(description = "参加标识: 0-不参加, 1-参加")
    private String joinFlag;
}
