package org.flowengine.community.application.testpaper.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 试卷保存DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record TestpaperSaveDTO(
        Long id,
        @NotBlank(message = "试卷标题不能为空")
        String title,
        String description,
        @Positive(message = "总分必须大于0")
        Integer totalScore,
        @Positive(message = "及格分必须大于0")
        Integer passScore,
        Integer timeLimit,
        Integer isShuffle,
        Integer showAnswer,
        Integer answerShowMode,
        Integer seeAllScore,
        String backgroundPhoto,
        String remindMode,
        Integer remindTime,
        String scoreGrade,
        Integer authAllUser,
        List<Map<String, String>> authUsers,
        List<QuestionDTO> questions,
        List<Long> deletedQuestionIds
) {
    /**
     * 以指定ID返回副本（用于更新场景，record保持不可变）
     */
    public TestpaperSaveDTO withId(Long newId) {
        return new TestpaperSaveDTO(newId, title, description, totalScore, passScore, timeLimit,
                isShuffle, showAnswer, answerShowMode, seeAllScore, backgroundPhoto, remindMode,
                remindTime, scoreGrade, authAllUser, authUsers, questions, deletedQuestionIds);
    }

    /**
     * 题目DTO
     */
    public record QuestionDTO(
            Long id,
            @NotBlank(message = "题目名称不能为空")
            String questionName,
            @NotNull(message = "题目类型不能为空")
            Integer questionType,
            @Positive(message = "题目分值必须大于0")
            Integer score,
            String rightAnswer,
            List<String> optionContent,
            Integer sort
    ) {}
}
