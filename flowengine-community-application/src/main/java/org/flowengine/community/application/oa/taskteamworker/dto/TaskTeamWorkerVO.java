package org.flowengine.community.application.oa.taskteamworker.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务参与人 VO
 */
@Data
@Schema(description = "任务参与人")
public class TaskTeamWorkerVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "记录ID")
    private Long id;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "参与人ID")
    private String workerId;

    @Schema(description = "参与人名称")
    private String workerName;

    @Schema(description = "角色(1-负责人 2-参与人)")
    private Integer roleType;

    @Schema(description = "加入时间")
    private LocalDateTime joinTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}