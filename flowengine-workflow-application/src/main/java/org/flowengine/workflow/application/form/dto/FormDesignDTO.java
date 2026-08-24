package org.flowengine.workflow.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 表单设计DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "表单设计")
public class FormDesignDTO implements Serializable {

    @Schema(description = "表单ID")
    private Long id;

    @Schema(description = "表单名称")
    private String name;

    @Schema(description = "表单编码")
    private String code;

    @Schema(description = "表单版本")
    private Integer version;

    @Schema(description = "状态: 0-草稿, 1-已部署")
    private Integer status;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "表单JSON配置")
    private String json;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "表单描述")
    private String description;
}
