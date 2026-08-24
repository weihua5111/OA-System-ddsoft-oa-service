package org.flowengine.questionnaire.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 题目选项持久化对象
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@TableName("fe_questionnaire_option")
public class QuestionOptionPO {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /**
     * 题目ID
     */
    private String questionId;

    /**
     * 选项内容
     */
    private String content;

    /**
     * 选项值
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
