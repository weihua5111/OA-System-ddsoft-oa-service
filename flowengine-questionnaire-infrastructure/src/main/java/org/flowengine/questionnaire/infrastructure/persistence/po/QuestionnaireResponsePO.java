package org.flowengine.questionnaire.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 问卷响应持久化对象
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@TableName("fe_questionnaire_response")
public class QuestionnaireResponsePO {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /**
     * 问卷ID
     */
    private String questionnaireId;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 用户姓名
     */
    private String userName;

    /**
     * 是否匿名
     */
    private Boolean anonymous;

    /**
     * 提交时间
     */
    private LocalDateTime submitTime;

    /**
     * IP地址
     */
    private String ipAddress;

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
