package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 业务专题查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务专题查询DTO")
public class BusinessSpecialQueryDTO {

    @Schema(description = "当前页码")
    private Integer pageNo = 1;

    @Schema(description = "每页大小")
    private Integer pageSize = 10;

    @Schema(description = "专题编码")
    private String specialCode;

    @Schema(description = "专题名称")
    private String specialName;

    @Schema(description = "专题类型")
    private String specialType;

    @Schema(description = "状态")
    private Integer status;

    @Schema(description = "关键字搜索")
    private String keyword;
}
