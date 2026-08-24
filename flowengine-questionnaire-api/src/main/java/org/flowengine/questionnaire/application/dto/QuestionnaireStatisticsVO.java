package org.flowengine.questionnaire.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 问卷统计 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "问卷统计信息")
public class QuestionnaireStatisticsVO {

    @Schema(description = "问卷ID")
    private String questionnaireId;

    @Schema(description = "问卷标题")
    private String title;

    @Schema(description = "总参与人数")
    private Long totalResponses;

    @Schema(description = "有效回答数")
    private Long validResponses;

    @Schema(description = "完成率")
    private Double completionRate;

    @Schema(description = "各题目统计")
    private List<QuestionStatisticsVO> questionStatistics;

    @Schema(description = "发布时间")
    private java.time.LocalDateTime publishTime;

    @Schema(description = "截止时间")
    private java.time.LocalDateTime closeTime;
}