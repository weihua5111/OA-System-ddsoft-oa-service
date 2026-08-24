package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 业务组合更新DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务组合更新DTO")
public class BusinessPortfolioUpdateDTO {

    @Schema(description = "组合ID")
    @NotNull(message = "组合ID不能为空")
    private Long id;

    @Schema(description = "组合编码")
    private String portfolioCode;

    @Schema(description = "组合名称")
    private String portfolioName;

    @Schema(description = "组合类型：1-标准组合 2-定制组合")
    private Integer portfolioType;

    @Schema(description = "组合图标")
    private String icon;

    @Schema(description = "关联的业务专题ID列表")
    private List<Long> specialIds;

    @Schema(description = "组合描述")
    private String description;

    @Schema(description = "预览图")
    private String previewImage;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}
