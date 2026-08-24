package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.ToString;

/**
 * 问卷题目选项PO
 */
@ToString(callSuper = true)
@TableName("qs_questionnaire_option")
@KeySequence("qs_questionnaire_option_seq")
public class QuestionnaireOptionPO extends CommunityBasePO {

    /**
     * 租户编码
     */
    private String tenantCode;

    /**
     * 题目ID
     */
    private Long questionId;

    /**
     * 选项内容
     */
    private String optionContent;

    /**
     * 选择次数
     */
    private Integer selectCount;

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

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public String getOptionContent() {
        return optionContent;
    }

    public void setOptionContent(String optionContent) {
        this.optionContent = optionContent;
    }

    public Integer getSelectCount() {
        return selectCount;
    }

    public void setSelectCount(Integer selectCount) {
        this.selectCount = selectCount;
    }

    public Integer getSort() {
        return sort;
    }

    public void setSort(Integer sort) {
        this.sort = sort;
    }
}
