package org.flowengine.community.application.oa.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 创建产品命令
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "创建产品命令")
public class ProductCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "产品ID(更新时传入)")
    private String id;

    @NotBlank(message = "产品名称不能为空")
    @Size(max = 100, message = "产品名称长度不能超过100")
    @Schema(description = "产品名称")
    private String productName;

    @NotBlank(message = "产品编码不能为空")
    @Size(max = 50, message = "产品编码长度不能超过50")
    @Schema(description = "产品编码")
    private String productCode;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "封面URL")
    private String coverUrl;

    @Size(max = 500, message = "产品描述长度不能超过500")
    @Schema(description = "产品描述")
    private String description;

    @Schema(description = "产品详情内容")
    private String content;

    @Schema(description = "状态: 0-下架 1-上架")
    private String status;

    @Schema(description = "备注")
    private String remark;
}