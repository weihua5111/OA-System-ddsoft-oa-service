package org.flowengine.questionnaire.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 答题记录持久化对象
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@TableName("fe_questionnaire_answer")
public class ResponseAnswerPO {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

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
    private Integer questionType;

    /**
     * 答案内容
     */
    private String answerContent;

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
