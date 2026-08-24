package org.flowengine.questionnaire.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 问卷创建/更新请求 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "问卷创建/更新请求")
public class QuestionnaireRequestDTO {

    @Schema(description = "问卷ID (更新时必填)")
    private String id;

    @NotBlank(message = "问卷标题不能为空")
    @Schema(description = "问卷标题")
    private String title;

    @Schema(description = "问卷描述")
    private String description;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "是否匿名")
    private Boolean anonymous = false;

    @Schema(description = "是否允许多次提交")
    private Boolean allowMultiple = false;

    @Schema(description = "最低参与人数")
    private Integer minResponses;

    @Schema(description = "最高参与人数")
    private Integer maxResponses;

    @Schema(description = "是否置顶")
    private Boolean topFlag = false;

    @Schema(description = "是否加精")
    private Boolean eliteFlag = false;

    @Schema(description = "备注")
    private String remark;
}