package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * OA步骤 DTO - 兼容oa-jees…系统接口
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "OA步骤")
public class OaStepDTO {
    private Long id;
    
    @Schema(description = "模型ID")
    private String modelid;
    
    @Schema(description = "步骤ID")
    private String stepid;
    
    @Schema(description = "步骤名称")
    private String name;
    
    @Schema(description = "排序号")
    private Integer ordnum;
    
    @Schema(description = "虚拟步骤ID")
    private Integer vstepid;
}
