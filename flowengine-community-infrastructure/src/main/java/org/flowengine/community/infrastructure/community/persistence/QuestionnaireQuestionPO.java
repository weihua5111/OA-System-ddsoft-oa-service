package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.ToString;

/**
 * 问卷题目PO
 */
@ToString(callSuper = true)
@TableName("qs_questionnaire_question")
@KeySequence("qs_questionnaire_question_seq")
public class QuestionnaireQuestionPO extends CommunityBasePO {

    /**
     * 租户编码
     */
    private String tenantCode;

    /**
     * 问卷ID
     */
    private Long questionnaireId;

    /**
     * 题目内容
     */
    private String questionContent;

    /**
     * 题目类型：radio-单选，checkbox-多选，textarea-问答，input-填空
     */
    private String questionType;

    /**
     * 是否必填：0-否，1-是
     */
    private String required;

    /**
     * 排序
     */
    private Integer sort;

    public String getTenantCode() {
        return tenantCode;
    }

    public void setTenantCode(String tenantCode) {
        this.tenantCode = tenantCode;
    }

    public Long getQuestionnaireId() {
        return questionnaireId;
    }

    public void setQuestionnaireId(Long questionnaireId) {
        this.questionnaireId = questionnaireId;
    }

    public String getQuestionContent() {
        return questionContent;
    }

    public void setQuestionContent(String questionContent) {
        this.questionContent = questionContent;
    }

    public String getQuestionType() {
        return questionType;
    }

    public void setQuestionType(String questionType) {
        this.questionType = questionType;
    }

    public String getRequired() {
        return required;
    }

    public void setRequired(String required) {
        this.required = required;
    }

    public Integer getSort() {
        return sort;
    }

    public void setSort(Integer sort) {
        this.sort = sort;
    }
}
