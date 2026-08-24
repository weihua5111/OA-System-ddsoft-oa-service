package org.flowengine.topic.domain.model.topic.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260329-陈伟华-办事专题实体
 * 迁移自 jeespring-framework/workSpecial/WorkSpecial.java
 */
@Data
@TableName("fe_topic_work_special")
public class TopicWorkSpecial implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 专题名称 */
    private String name;

    /** 栏目ID */
    private String columnId;

    /** 栏目名称 */
    private String columnName;

    /** 类型 */
    private String type;

    /** 类型名称 */
    private String typeName;

    /** 分类 */
    private String classification;

    /** 默认应用 */
    private String defaultApp;

    /** 显示按钮(逗号分割) */
    private String showButton;

    /** 背景图片 */
    private String image;

    /** 应用ID列表(逗号分割) */
    private String applicationId;

    /** 背景类型 */
    private String backgroundType;

    /** 渐变色 */
    private String gradient;

    /** 创建人 */
    private String createUser;

    /** 创建人头像 */
    private String createPhoto;

    /** Logo地址 */
    private String logo;

    /** 标题 */
    private String title;

    /** 菜单ID */
    private String menuId;

    /** 菜单名称 */
    private String menuName;

    /** 样式 */
    private String style;

    /** 备注 */
    private String remark;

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

    /** 删除标志（0:正常, 1:删除） */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}
