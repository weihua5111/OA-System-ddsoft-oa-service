package org.flowengine.workflow.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 表单字段 DTO - 用于表单字段信息展示
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@Schema(description = "表单字段")
public class FormFieldDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "字段类型: input, select, radio, checkbox, date, etc.")
    private String type;

    @Schema(description = "字段标签")
    private String label;

    @Schema(description = "字段属性名")
    private String prop;

    @Schema(description = "占位提示")
    private String placeholder;

    @Schema(description = "默认值")
    private Object defaultValue;

    @Schema(description = "是否禁用")
    private Boolean disabled;

    @Schema(description = "是否只读")
    private Boolean readonly;

    @Schema(description = "是否必填")
    private Boolean required;

    @Schema(description = "栅栏宽度 (1-24)")
    private Integer span;

    @Schema(description = "字典数据")
    private List<DicItemDTO> dicData;

    @Schema(description = "验证规则")
    private List<String> rules;

    @Schema(description = "其他配置(JSON)")
    private String options;

    @Schema(description = "排序")
    private Integer sort;
}
