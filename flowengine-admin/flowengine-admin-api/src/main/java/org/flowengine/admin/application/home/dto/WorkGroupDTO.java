package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 工作小组DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "工作小组DTO")
public class WorkGroupDTO {

    @Schema(description = "小组ID")
    private String id;

    @Schema(description = "小组名称")
    private String name;

    @Schema(description = "小组描述")
    private String description;

    @Schema(description = "成员数量")
    private Integer memberCount;

    @Schema(description = "任务总数")
    private Integer taskCount;

    @Schema(description = "已完成任务数")
    private Integer completedCount;

    @Schema(description = "封面图片")
    private String coverImage;
}
