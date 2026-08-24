package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.ToString;

import java.io.Serial;

/**
 * 问卷答案PO
 */
@ToString(callSuper = true)
@TableName("qs_questionnaire_answer")
@KeySequence("qs_questionnaire_answer_seq")
public class QuestionnaireAnswerPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 问卷ID
     */
    private Long questionnaireId;

    /**
     * 题目ID
     */
    private Long questionId;

    /**
     * 用户ID（匿名时为空）
     */
    private String userId;

    /**
     * 用户名（匿名时为"匿名用户"）
     */
    private String userName;

    /**
     * 答案内容（选项ID或文本答案）
     */
    private String answerContent;

    public Long getQuestionnaireId() {
        return questionnaireId;
    }

    public void setQuestionnaireId(Long questionnaireId) {
        this.questionnaireId = questionnaireId;
    }

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getAnswerContent() {
        return answerContent;
    }

    public void setAnswerContent(String answerContent) {
        this.answerContent = answerContent;
    }
}
