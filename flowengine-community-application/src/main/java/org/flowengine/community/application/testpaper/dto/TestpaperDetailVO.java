package org.flowengine.community.application.testpaper.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 试卷详情VO（用于预览和答题）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record TestpaperDetailVO(
        Long id,
        String title,
        String description,
        Integer totalScore,
        Integer passScore,
        Integer timeLimit,
        Integer isShuffle,
        Integer showAnswer,
        Integer state,
        Integer answerShowMode,
        Integer seeAllScore,
        String backgroundPhoto,
        Integer submitCount,
        String createBy,
        String createByName,
        LocalDateTime createTime,
        List<QuestionVO> questions,
        Boolean isSubmitted,
        Integer userScore
) {
    /**
     * 题目VO（不含答案或含答案取决于showAnswer设置）
     */
    public record QuestionVO(
            Long id,
            String questionName,
            Integer questionType,
            Integer score,
            String rightAnswer,
            List<String> optionContent,
            Integer sort
    ) {}

    /**
     * 创建副本，根据是否显示答案过滤
     */
    public TestpaperDetailVO filterAnswer(boolean showAnswer) {
        if (showAnswer && this.questions != null) {
            List<QuestionVO> filteredQuestions = this.questions.stream()
                    .map(q -> new QuestionVO(
                            q.id(), q.questionName(), q.questionType(), q.score(),
                            q.rightAnswer(), q.optionContent(), q.sort()))
                    .toList();
            return new TestpaperDetailVO(
                    this.id, this.title, this.description, this.totalScore, this.passScore,
                    this.timeLimit, this.isShuffle, this.showAnswer, this.state,
                    this.answerShowMode, this.seeAllScore, this.backgroundPhoto,
                    this.submitCount, this.createBy, this.createByName, this.createTime,
                    filteredQuestions, this.isSubmitted, this.userScore);
        }
        if (!showAnswer && this.questions != null) {
            List<QuestionVO> filteredQuestions = this.questions.stream()
                    .map(q -> new QuestionVO(
                            q.id(), q.questionName(), q.questionType(), q.score(),
                            null, q.optionContent(), q.sort()))
                    .toList();
            return new TestpaperDetailVO(
                    this.id, this.title, this.description, this.totalScore, this.passScore,
                    this.timeLimit, this.isShuffle, this.showAnswer, this.state,
                    this.answerShowMode, this.seeAllScore, this.backgroundPhoto,
                    this.submitCount, this.createBy, this.createByName, this.createTime,
                    filteredQuestions, this.isSubmitted, this.userScore);
        }
        return this;
    }
}
