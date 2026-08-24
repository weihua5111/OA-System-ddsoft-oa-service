package org.flowengine.community.application.testpaper.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 答案提交DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record AnswerSubmitDTO(
        @NotNull(message = "试卷ID不能为空")
        Long testpaperId,
        @NotEmpty(message = "答案列表不能为空")
        List<AnswerItemDTO> answers
) {
    /**
     * 答案项DTO
     */
    public record AnswerItemDTO(
            @NotNull(message = "题目ID不能为空")
            Long questionId,
            String answer
    ) {}
}
