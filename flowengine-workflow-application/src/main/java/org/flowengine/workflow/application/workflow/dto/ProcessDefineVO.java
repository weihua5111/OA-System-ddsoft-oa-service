package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 流程定义VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程定义响应对象")
public class ProcessDefineVO {
    @Schema(description = "流程定义ID")
    private Long id;

    @Schema(description = "流程定义Key")
    private String procDefKey;

    @Schema(description = "流程定义名称")
    private String procDefName;

    @Schema(description = "流程定义版本")
    private Integer version;

    @Schema(description = "流程分类ID")
    private String categoryId;

    @Schema(description = "流程分类名称")
    private String categoryName;

    @Schema(description = "流程描述")
    private String description;

    @Schema(description = "流程状态: 0-草稿, 1-已发布, 2-禁用")
    private Integer status;

    @Schema(description = "BPMN流程JSON")
    private String modelEditorJson;

    @Schema(description = "流程SVG图片")
    private String modelSvgXml;

    @Schema(description = "表单配置JSON")
    private String formJson;

    @Schema(description = "表单类型: custom-自定义表单, flowable-Flowable表单")
    private String formType;

    @Schema(description = "是否支持外部调用")
    private String externalUse;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新人")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
