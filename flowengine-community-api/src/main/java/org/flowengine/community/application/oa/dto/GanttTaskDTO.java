package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 甘特图任务DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "甘特图任务DTO")
public class GanttTaskDTO {
    @Schema(description = "任务ID") private String id;
    @Schema(description = "任务名称") private String name;
    @Schema(description = "阶段ID") private String stageId;
    @Schema(description = "负责人") private String assignee;
    @Schema(description = "开始日期") private String startDate;
    @Schema(description = "结束日期") private String endDate;
    @Schema(description = "进度") private int progress;
    @Schema(description = "依赖任务ID") private String dependencyId;
    @Schema(description = "子任务") private java.util.List<GanttTaskDTO> children;
}