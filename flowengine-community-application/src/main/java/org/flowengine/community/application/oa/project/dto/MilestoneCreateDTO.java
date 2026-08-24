package org.flowengine.community.application.oa.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Schema(description = "创建项目里程碑命令")
public class MilestoneCreateDTO {
    @NotBlank(message = "项目ID不能为空")
    @Schema(description = "项目ID")
    private String projectId;
    @NotBlank(message = "里程碑名称不能为空")
    @Schema(description = "里程碑名称")
    private String name;
    @Schema(description = "计划完成日期")
    private LocalDateTime planDate;
    @Schema(description = "备注")
    private String remark;
}
