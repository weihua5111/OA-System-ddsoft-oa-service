package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 业务配置VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务配置VO")
public class BusinessConfigVO {

    @Schema(description = "配置ID")
    private Long id;

    @Schema(description = "配置编码")
    private String configCode;

    @Schema(description = "配置名称")
    private String configName;

    @Schema(description = "配置分类ID")
    private Long categoryId;

    @Schema(description = "配置分类名称")
    private String categoryName;

    @Schema(description = "业务组合ID")
    private Long portfolioId;

    @Schema(description = "业务组合名称")
    private String portfolioName;

    @Schema(description = "配置类型(JSON/KEY-VALUE/XML)")
    private String configType;

    @Schema(description = "配置值/配置内容")
    private String configValue;

    @Schema(description = "配置描述")
    private String description;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "版本号")
    private Integer version;

    @Schema(description = "是否可导出")
    private Integer exportable;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "备注")
    private String remark;
}
