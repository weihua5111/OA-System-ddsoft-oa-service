package org.flowengine.admin.application.meeting.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 会议参与部门VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议参与部门VO")
public class MeetingDeptVO implements Serializable {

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

    @Schema(description = "类型: 1-参与, 2-请假")
    private String type;

    @Schema(description = "报名人数")
    private Integer joinCount;

    @Schema(description = "请假人数")
    private Integer leaveCount;

    @Schema(description = "是否已读: 0-未读, 1-已读")
    private Integer readFlag;

    @Schema(description = "备注")
    private String memo;
}
