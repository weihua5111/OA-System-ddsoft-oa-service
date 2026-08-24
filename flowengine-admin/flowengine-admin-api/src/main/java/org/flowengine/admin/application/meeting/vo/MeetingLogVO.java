package org.flowengine.admin.application.meeting.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会议日志VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议日志VO")
public class MeetingLogVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "日志ID")
    private String id;

    @Schema(description = "创建时间")
    private LocalDateTime createDate;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "日志内容")
    private String memo;
}
