package org.flowengine.community.domain.model.testpaper.aggregate;

import lombok.*;
import java.time.LocalDateTime;

/**
 * 试卷题目聚合根
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TestpaperQuestion {
    
    /**
     * 题目ID
     */
    private String id;
    
    /**
     * 试卷ID
     */
    private String testpaperId;
    
    /**
     * 题目类型：1-单选题，2-多选题，3-判断题，4-简答题
     */
    private Integer type;
    
    /**
     * 题干
     */
    private String stem;
    
    /**
     * 答案选项，JSON格式
     */
    private String options;
    
    /**
     * 正确答案
     */
    private String answer;
    
    /**
     * 解析
     */
    private String analysis;
    
    /**
     * 分值
     */
    private Integer score;
    
    /**
     * 难度：1-简单，2-中等，3-困难
     */
    private Integer difficulty;
    
    /**
     * 排序
     */
    private Integer sortOrder;
    
    /**
     * 创建时间
     */
    private LocalDateTime createTime;
    
    /**
     * 创建人
     */
    private Long createBy;

    // ==================== 兼容旧字段名（RepositoryImpl 使用） ====================

    /**
     * 兼容旧字段名 questionName -> stem
     */
    public String getQuestionName() {
        return this.stem;
    }

    public void setQuestionName(String questionName) {
        this.stem = questionName;
    }

    /**
     * 兼容旧字段名 questionType -> type
     */
    public Integer getQuestionType() {
        return this.type;
    }

    public void setQuestionType(Integer questionType) {
        this.type = questionType;
    }

    /**
     * 兼容旧字段名 rightAnswer -> answer
     */
    public String getRightAnswer() {
        return this.answer;
    }

    public void setRightAnswer(String rightAnswer) {
        this.answer = rightAnswer;
    }

    /**
     * 兼容旧字段名 optionContent -> options
     */
    public String getOptionContent() {
        return this.options;
    }

    public void setOptionContent(String optionContent) {
        this.options = optionContent;
    }

    /**
     * 兼容旧字段名 updateBy -> createBy
     */
    public String getUpdateBy() {
        return createBy != null ? String.valueOf(createBy) : null;
    }

    public void setUpdateBy(String updateBy) {
        this.createBy = (updateBy != null && !updateBy.isEmpty()) ? Long.parseLong(updateBy) : null;
    }

    /**
     * 兼容旧字段名 updateTime -> createTime
     */
    public LocalDateTime getUpdateTime() {
        return this.createTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.createTime = updateTime;
    }

    /**
     * 兼容旧字段名 delFlag，题目默认未删除
     */
    public String getDelFlag() {
        return "0";
    }

    public void setDelFlag(String delFlag) {
        // 忽略，只读字段
    }

    /**
     * 兼容旧字段名 sort -> sortOrder
     */
    public Integer getSort() {
        return this.sortOrder;
    }

    public void setSort(Integer sort) {
        this.sortOrder = sort;
    }
}
