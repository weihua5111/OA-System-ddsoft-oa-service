package org.flowengine.market.application.common.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 市场分类视图对象
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "市场分类视图对象")
public class MarketCategoryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "分类ID")
    private String id;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "分类编码")
    private String categoryCode;

    @Schema(description = "父级ID")
    private String parentId;

    @Schema(description = "模块标识")
    private String module;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "状态: 0-正常 1-禁用")
    private Integer status;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
