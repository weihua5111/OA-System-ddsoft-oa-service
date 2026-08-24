package org.flowengine.questionnaire.domain.model.questionnaire.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.Entity;

/**
 * 题目选项
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Getter
@Setter
public class QuestionOption extends Entity<QuestionOption> {

    /**
     * 题目ID
     */
    private String questionId;

    /**
     * 选项内容
     */
    private String content;

    /**
     * 选项值（用于数据统计）
     */
    private String value;

    /**
     * 排序号
     */
    private Integer sortOrder;

    /**
     * 是否默认选中
     */
    private Boolean isDefault;

    public QuestionOption() {
        super();
        initEntity(null, null);
        this.sortOrder = 0;
        this.isDefault = false;
    }

    public QuestionOption(String content, String value) {
        this();
        this.content = content;
        this.value = value;
    }

    @Override
    protected Class<QuestionOption> getType() {
        return QuestionOption.class;
    }
}
