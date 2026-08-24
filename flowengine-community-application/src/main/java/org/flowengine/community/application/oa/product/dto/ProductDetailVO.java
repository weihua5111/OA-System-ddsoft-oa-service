package org.flowengine.community.application.oa.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 产品详情视图对象
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "产品详情视图对象")
public class ProductDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "产品ID")
    private String id;

    @Schema(description = "产品名称")
    private String productName;

    @Schema(description = "产品编码")
    private String productCode;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "封面URL")
    private String coverUrl;

    @Schema(description = "产品描述")
    private String description;

    @Schema(description = "产品详情内容(富文本)")
    private String content;

    @Schema(description = "状态: 0-下架 1-上架")
    private String status;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}