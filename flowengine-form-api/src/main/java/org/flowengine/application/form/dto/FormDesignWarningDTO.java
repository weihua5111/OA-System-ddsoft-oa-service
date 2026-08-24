package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 20260328-陈伟华-表单预警 DTO
 * 迁移自 jeespring-formdesign/FormDesignWarning.java
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "表单预警")
public class FormDesignWarningDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "预警ID")
    private String id;

    @Schema(description = "表单设计ID")
    private String formDesignId;

    @Schema(description = "表单ID")
    private Integer formId;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "字段名称")
    private String fieldName;

    @Schema(description = "预警值")
    private String warningValue;

    @Schema(description = "最小值")
    private String minNum;

    @Schema(description = "最大值")
    private String maxNum;

    @Schema(description = "人员名称")
    private String userName;

    @Schema(description = "人员列表")
    private String userList;

    @Schema(description = "颜色")
    private String color;
}
