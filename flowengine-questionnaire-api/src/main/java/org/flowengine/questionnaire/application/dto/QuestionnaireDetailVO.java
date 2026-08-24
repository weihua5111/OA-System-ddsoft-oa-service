package org.flowengine.questionnaire.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 问卷详情 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "问卷详情")
public class QuestionnaireDetailVO {

    @Schema(description = "问卷ID")
    private String id;

    @NotBlank(message = "问卷标题不能为空")
    @Schema(description = "问卷标题")
    private String title;

    @Schema(description = "问卷描述")
    private String description;

    @Schema(description = "状态: DRAFT-草稿, PUBLISHED-已发布, CLOSED-已关闭")
    private String status;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "是否匿名")
    private Boolean anonymous;

    @Schema(description = "是否允许多次提交")
    private Boolean allowMultiple;

    @Schema(description = "最低参与人数")
    private Integer minResponses;

    @Schema(description = "最高参与人数")
    private Integer maxResponses;

    @Schema(description = "当前参与人数")
    private Integer responseCount;

    @Schema(description = "题目列表")
    private List<QuestionVO> questions;

    @Schema(description = "创建者ID")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者ID")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "是否置顶")
    private Boolean topFlag;

    @Schema(description = "是否加精")
    private Boolean eliteFlag;

    @Schema(description = "备注")
    private String remark;
}