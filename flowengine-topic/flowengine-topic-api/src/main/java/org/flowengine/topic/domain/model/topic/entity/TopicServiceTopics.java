package org.flowengine.topic.domain.model.topic.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260329-陈伟华-服务专题实体
 * 迁移自 jeespring-framework/serviceTopics/ServiceTopics.java
 */
@Data
@TableName("fe_topic_service_topics")
public class TopicServiceTopics implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 综合设置名称 */
    private String comprehensiveName;

    /** 栏目ID */
    private String comprehensiveColumnId;

    /** 类型 */
    private String comprehensiveType;

    /** 背景图片 */
    private String comprehensiveImage;

    /** 头部标题 */
    private String headTitle;

    /** 头部颜色 */
    private String headColor;

    /** 头部宽度 */
    private String headWidth;

    /** 头部高度 */
    private String headHeight;

    /** 头部内容 */
    private String headContent;

    /** 头部背景图 */
    private String headImage;

    /** 头部类型 */
    private String headType;

    /** 头部背景类型 */
    private String headBackgroundType;

    /** 头部渐变色 */
    private String headGradient;

    /** Tab名称 */
    private String tabName;

    /** Tab内容 */
    private String tabContent;

    /** Tab图片 */
    private String tabImage;

    /** Tab类型 */
    private String tabType;

    /** 右区标题 */
    private String rightTitle;

    /** 右区内容 */
    private String rightContent;

    /** 右区类型 */
    private String rightType;

    /** 创建人名称 */
    private String createName;

    /** 栏目名称 */
    private String columnName;

    /** 类型名称 */
    private String comprehensiveTypeName;

    /** 显示右边 */
    private String showRight;

    /** 背景类型 */
    private String backgroundType;

    /** 背景渐变色 */
    private String gradient;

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
