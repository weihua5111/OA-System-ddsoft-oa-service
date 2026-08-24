package org.flowengine.questionnaire.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 问卷查询 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "问卷查询条件")
public class QuestionnaireQueryDTO {

    @Schema(description = "关键词搜索")
    private String keyword;

    @Schema(description = "状态: DRAFT, PUBLISHED, CLOSED")
    private String status;

    @Schema(description = "开始日期")
    private String startDate;

    @Schema(description = "结束日期")
    private String endDate;

    @Schema(description = "页码")
    private Integer pageNum = 1;

    @Schema(description = "每页大小")
    private Integer pageSize = 10;
}