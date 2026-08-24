package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 在线表单创建DTO
 */
@Data
@Schema(description = "在线表单创建DTO")
public class OnlineFormCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "表单名称不能为空")
    @Schema(description = "表单名称")
    private String name;

    @Schema(description = "表单描述")
    private String description;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "标签(逗号分隔)")
    private String tags;

    @Schema(description = "封面图")
    private String coverImage;

    @Schema(description = "设计内容(JSON)")
    private String designContent;

    @Schema(description = "schema内容(JSON)")
    private String schemaContent;

    @Schema(description = "主题色")
    private String themeColor;

    @Schema(description = "允许提交次数限制")
    private Integer submitLimit;

    @Schema(description = "允许匿名提交")
    private Boolean allowAnonymous;

    @Schema(description = "提交后跳转URL")
    private String redirectUrl;

    @Schema(description = "通知邮箱")
    private List<String> notifyEmails;
}
