package org.flowengine.questionnaire.domain.model.questionnaire.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.Entity;

/**
 * 答题记录
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Getter
@Setter
public class ResponseAnswer extends Entity<ResponseAnswer> {

    /**
     * 响应ID
     */
    private String responseId;

    /**
     * 题目ID
     */
    private String questionId;

    /**
     * 题目类型
     */
    private QuestionType questionType;

    /**
     * 答案内容
     * <p>
     * 选择题：选项ID列表，逗号分隔
     * 填空题：文本内容
     * 评分题：分数值
     */
    private String answerContent;

    /**
     * 答案选项列表（解析后的选项）
     */
    private String[] selectedOptions;

    /**
     * 填空答案文本
     */
    private String textAnswer;

    /**
     * 评分分数
     */
    private Integer scoreAnswer;

    public ResponseAnswer() {
        super();
        initEntity(null, null);
    }

    public ResponseAnswer(String questionId, QuestionType questionType, String answerContent) {
        this();
        this.questionId = questionId;
        this.questionType = questionType;
        this.answerContent = answerContent;
        parseAnswerContent();
    }

    @Override
    protected Class<ResponseAnswer> getType() {
        return ResponseAnswer.class;
    }

    /**
     * 解析答案内容
     */
    private void parseAnswerContent() {
        if (answerContent == null) {
            return;
        }
        switch (questionType) {
            case SINGLE_CHOICE, MULTIPLE_CHOICE -> this.selectedOptions = answerContent.split(",");
            case FILL_BLANK -> this.textAnswer = answerContent;
            case RATING -> {
                try {
                    this.scoreAnswer = Integer.parseInt(answerContent);
                } catch (NumberFormatException e) {
                    this.scoreAnswer = 0;
                }
            }
        }
    }
}
