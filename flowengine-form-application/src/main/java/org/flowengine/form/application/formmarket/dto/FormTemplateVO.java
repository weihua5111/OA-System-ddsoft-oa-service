package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 表单模板VO
 */
@Data
@Schema(description = "表单模板VO")
public class FormTemplateVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "模板ID")
    private String id;

    @Schema(description = "模板名称")
    private String name;

    @Schema(description = "模板描述")
    private String description;

    @Schema(description = "封面图")
    private String coverImage;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "标签")
    private String tags;

    @Schema(description = "价格")
    private BigDecimal price;

    @Schema(description = "是否免费")
    private Boolean isFree;

    @Schema(description = "使用次数")
    private Integer useCount;

    @Schema(description = "收藏数量")
    private Integer favoriteCount;

    @Schema(description = "是否已收藏")
    private Boolean isFavorited;

    @Schema(description = "发布状态")
    private String publishStatus;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
