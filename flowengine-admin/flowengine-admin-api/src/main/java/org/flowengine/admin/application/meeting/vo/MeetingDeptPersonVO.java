package org.flowengine.admin.application.meeting.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 会议部门人员VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议部门人员VO")
public class MeetingDeptPersonVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID")
    private String id;

    @Schema(description = "会议ID")
    private String meetingId;

    @Schema(description = "部门ID")
    private Long deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "用户头像")
    private String userAvatar;

    @Schema(description = "类型: 1-参与, 2-请假")
    private String type;

    @Schema(description = "签到标识: 0-未签到, 1-已签到")
    private Integer signFlag;
}
