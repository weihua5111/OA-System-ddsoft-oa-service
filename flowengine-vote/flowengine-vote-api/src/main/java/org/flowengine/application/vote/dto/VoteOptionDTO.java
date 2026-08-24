package org.flowengine.application.vote.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 20260417-投票选项DTO
 */
@Data
public class VoteOptionDTO {

    /** 主键ID */
    private Long id;

    /** 投票ID */
    private Long parentId;

    /** 选项标题/问题 */
    @NotBlank(message = "选项标题不能为空")
    private String contentTitle;

    /** 选择类型：1-单选 2-多选 */
    @NotNull(message = "选择类型不能为空")
    private String choiceType;

    /** 多选时最少要选多少个 */
    private Integer minChoiceNum;

    /** 多选时最大可以选多少个 */
    private Integer maxChoiceNum;

    /** 选项内容列表 */
    @NotNull(message = "选项内容不能为空")
    private List<String> content;

    /** 删除标志 */
    private String delFlag;
}
