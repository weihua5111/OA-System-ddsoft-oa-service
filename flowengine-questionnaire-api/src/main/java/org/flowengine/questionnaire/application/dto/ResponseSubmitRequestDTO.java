package org.flowengine.questionnaire.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 问卷响应提交请求 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "问卷响应提交请求")
public class ResponseSubmitRequestDTO {

    @Schema(description = "问卷ID")
    private String questionnaireId;

    @Schema(description = "响应者ID (匿名时为空)")
    private String respondentId;

    @Schema(description = "答案列表")
    private List<AnswerRequestDTO> answers;

    @Schema(description = "提交时间")
    private java.time.LocalDateTime submitTime;
}