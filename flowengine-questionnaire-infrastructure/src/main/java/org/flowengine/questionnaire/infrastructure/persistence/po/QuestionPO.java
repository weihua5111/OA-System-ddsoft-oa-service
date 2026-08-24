package org.flowengine.questionnaire.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 问卷题目持久化对象
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@TableName("fe_questionnaire_question")
public class QuestionPO {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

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
    private Integer type;

    /**
     * 是否必填
     */
    private Boolean required;

    /**
     * 排序号
     */
    private Integer sortOrder;

    /**
     * 最大字数（填空题）
     */
    private Integer maxLength;

    /**
     * 最小字数（填空题）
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

    /**
     * 创建者
     */
    private String createBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    private String updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 删除标志
     */
    @TableLogic
    private Integer delFlag;
}
