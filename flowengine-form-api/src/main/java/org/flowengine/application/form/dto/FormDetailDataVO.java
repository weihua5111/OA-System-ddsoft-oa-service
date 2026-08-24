package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 20260605-表单明细数据 VO
 * 用于表单明细数据查询结果
 */
@Data
@Builder
@Schema(description = "表单明细数据")
public class FormDetailDataVO {

    @Schema(description = "列配置")
    private List<Map<String, Object>> column;

    @Schema(description = "数据列表")
    private List<Map<String, Object>> data;

    @Schema(description = "总数")
    private Long total;
}
