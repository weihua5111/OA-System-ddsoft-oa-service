package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 业务组合VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务组合VO")
public class BusinessPortfolioVO {

    @Schema(description = "组合ID")
    private Long id;

    @Schema(description = "组合编码")
    private String portfolioCode;

    @Schema(description = "组合名称")
    private String portfolioName;

    @Schema(description = "组合图标")
    private String icon;

    @Schema(description = "业务专题ID")
    private Long specialId;

    @Schema(description = "业务专题名称")
    private String specialName;

    @Schema(description = "组合描述")
    private String description;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status;

    @Schema(description = "配置项数量")
    private Integer configCount;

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
