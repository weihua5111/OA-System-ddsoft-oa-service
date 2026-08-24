package org.flowengine.questionnaire.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 问卷创建/更新请求DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class QuestionnaireRequestDTO {

    /**
     * 问卷ID（更新时需要）
     */
    private String id;

    /**
     * 问卷标题
     */
    @NotBlank(message = "问卷标题不能为空")
    private String title;

    /**
     * 问卷描述
     */
    private String description;

    /**
     * 分类ID
     */
    @NotBlank(message = "分类不能为空")
    private String categoryId;

    /**
     * 访问权限（1-所有人 2-指定人 3-仅创建人）
     */
    private String accessFlag = "1";

    /**
     * 是否匿名（0-否 1-是）
     */
    private String anonymousFlag = "0";

    /**
     * 开始时间
     */
    private LocalDateTime beginTime;

    /**
     * 结束时间
     */
    private LocalDateTime endTime;

    /**
     * 题目列表
     */
    private List<QuestionRequestDTO> questions;
}
