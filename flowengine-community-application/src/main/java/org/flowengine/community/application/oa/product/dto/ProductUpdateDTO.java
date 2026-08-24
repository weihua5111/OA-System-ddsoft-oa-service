package org.flowengine.community.application.oa.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 更新产品命令
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "更新产品命令")
public class ProductUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "产品ID")
    private String id;

    @Size(max = 100, message = "产品名称长度不能超过100")
    @Schema(description = "产品名称")
    private String productName;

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