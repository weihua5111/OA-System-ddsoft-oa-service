package org.flowengine.community.application.oa.service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 创建服务分类命令
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "创建服务分类命令")
public class ServiceCategoryCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "分类ID(更新时传入)")
    private String id;

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 50, message = "分类名称长度不能超过50")
    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "父分类ID")
    private String parentId;

    @Size(max = 30, message = "分类编码长度不能超过30")
    @Schema(description = "分类编码")
    private String code;

    @Schema(description = "分类图标")
    private String icon;

    @Schema(description = "分类颜色")
    private String color;

    @Size(max = 200, message = "备注长度不能超过200")
    @Schema(description = "分类描述/备注")
    private String memo;

    @Schema(description = "排序号")
    private Integer sort = 0;

    @Schema(description = "状态: 0-禁用 1-启用")
    private String status;
}