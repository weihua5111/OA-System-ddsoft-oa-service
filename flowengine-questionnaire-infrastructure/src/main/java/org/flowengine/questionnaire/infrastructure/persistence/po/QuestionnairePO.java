package org.flowengine.questionnaire.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 问卷持久化对象
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@TableName("fe_questionnaire")
public class QuestionnairePO {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /**
     * 问卷标题
     */
    private String title;

    /**
     * 问卷描述
     */
    private String description;

    /**
     * 分类ID
     */
    private String categoryId;

    /**
     * 访问权限（1-所有人 2-指定人 3-仅创建人）
     */
    private String accessFlag;

    /**
     * 是否匿名（0-否 1-是）
     */
    private String anonymousFlag;

    /**
     * 问卷状态（0-草稿 1-已发布 2-已关闭）
     */
    private Integer status;

    /**
     * 开始时间
     */
    private LocalDateTime beginTime;

    /**
     * 结束时间
     */
    private LocalDateTime endTime;

    /**
     * 响应数量
     */
    private Integer responseCount;

    /**
     * 是否置顶
     */
    private Boolean topFlag;

    /**
     * 是否加精
     */
    private Boolean eliteFlag;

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
     * 删除标志（0-未删除 1-已删除）
     */
    @TableLogic
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}
