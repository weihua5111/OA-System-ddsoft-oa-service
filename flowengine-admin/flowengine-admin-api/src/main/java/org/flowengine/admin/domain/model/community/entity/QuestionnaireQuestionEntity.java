package org.flowengine.admin.domain.model.community.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 问卷题目实体 - 对应表 community_questionnaire_question
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("community_questionnaire_question")
public class QuestionnaireQuestionEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 问卷ID */
    private Long questionnaireId;

    /** 题目编号 */
    private Integer questionNo;

    /** 题目类型：single-单选 multiple-多选 input-输入 */
    private String questionType;

    /** 题目标题 */
    private String questionTitle;

    /** 选项（用|||分隔） */
    private String options;

    /** 是否必填：0-否 1-是 */
    private String isRequired;

    /** 排序 */
    private Integer sort;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;

    // ==================== 常量定义 ====================
    public static final String TYPE_SINGLE = "single";
    public static final String TYPE_MULTIPLE = "multiple";
    public static final String TYPE_INPUT = "input";

    public static final String IS_REQUIRED_NO = "0";
    public static final String IS_REQUIRED_YES = "1";
}
