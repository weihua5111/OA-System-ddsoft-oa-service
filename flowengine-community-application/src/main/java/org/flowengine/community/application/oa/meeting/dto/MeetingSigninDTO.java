package org.flowengine.community.application.oa.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 会议签到命令
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "会议签到命令")
public class MeetingSigninDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "会议ID")
    private String meetingId;

    @Schema(description = "签到方式: qrcode-二维码 gps-定位 manual-手动")
    private String signinType;

    @Schema(description = "签到备注")
    private String memo;
}