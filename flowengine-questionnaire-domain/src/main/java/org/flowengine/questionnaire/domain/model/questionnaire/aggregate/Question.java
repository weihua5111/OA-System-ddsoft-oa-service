package org.flowengine.questionnaire.domain.model.questionnaire.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.Entity;

import java.util.ArrayList;
import java.util.List;

/**
 * 问卷题目
 * <p>
 * 题目是问卷的子实体，支持多种题型
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Getter
@Setter
public class Question extends Entity<Question> {

    /**
     * 问卷ID
     */
    private String questionnaireId;

    /**
     * 题目内容
     */
    private String content;

    /**
     * 题目类型（1-单选 2-多选 3-填空 4-评分）
     */
    private QuestionType questionType;

    /**
     * 是否必填
     */
    private Boolean required;

    /**
     * 排序号
     */
    private Integer sortOrder;

    /**
     * 选项列表（用于单选、多选）
     */
    private List<QuestionOption> options = new ArrayList<>();

    /**
     * 最大字数（用于填空题）
     */
    private Integer maxLength;

    /**
     * 最小字数（用于填空题）
     */
    private Integer minLength;

    /**
     * 评分范围最小值
     */
    private Integer minScore;

    /**
     * 评分范围最大值
     */
    private Integer maxScore;

    public Question() {
        super();
        initEntity(null, null);
        this.required = false;
        this.sortOrder = 0;
    }

    public Question(String content, QuestionType questionType) {
        this();
        this.content = content;
        this.questionType = questionType;
    }

    @Override
    protected Class<Question> getType() {
        return Question.class;
    }

    /**
     * 添加选项
     */
    public void addOption(QuestionOption option) {
        option.setSortOrder(options.size() + 1);
        this.options.add(option);
    }

    /**
     * 判断是否为选择题
     */
    public boolean isChoiceQuestion() {
        return questionType == QuestionType.SINGLE_CHOICE || questionType == QuestionType.MULTIPLE_CHOICE;
    }

    /**
     * 判断是否为评分题
     */
    public boolean isRatingQuestion() {
        return questionType == QuestionType.RATING;
    }
}