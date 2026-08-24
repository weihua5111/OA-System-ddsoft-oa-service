package org.flowengine.admin.application.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 会议催办DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议催办DTO")
public class MeetingRemindDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "会议ID")
    private String meetingId;

    @Schema(description = "部门ID列表")
    private List<Long> deptIds;

    @Schema(description = "用户ID列表")
    private List<Long> userIds;

    @Schema(description = "内容URL")
    private String contentUrl;

    @Schema(description = "APP内容URL")
    private String appContentUrl;
}
