package org.flowengine.community.application.oa.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Schema(description = "项目里程碑视图对象")
public class ProjectMilestoneVO {
    @Schema(description = "里程碑ID")
    private String id;
    @Schema(description = "项目ID")
    private String projectId;
    @Schema(description = "里程碑名称")
    private String name;
    @Schema(description = "计划完成日期")
    private LocalDateTime planDate;
    @Schema(description = "实际完成日期")
    private LocalDateTime actualDate;
    @Schema(description = "状态（0未完成 1已完成）")
    private Integer status;
    @Schema(description = "备注")
    private String remark;
}
