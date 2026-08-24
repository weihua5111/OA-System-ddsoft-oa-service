package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 工作小组成员进度DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "工作小组成员进度DTO")
public class WorkGroupMemberDTO {

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "用户头像")
    private String avatar;

    @Schema(description = "参与项目数")
    private Integer projectCount;

    @Schema(description = "任务总数")
    private Integer taskCount;

    @Schema(description = "已完成任务数")
    private Integer finishCount;

    @Schema(description = "未完成任务数")
    private Integer unfinishCount;

    @Schema(description = "截止日期任务数")
    private Integer deadlineCount;

    @Schema(description = "截止率(%)")
    private Double deadlineRate;
}
