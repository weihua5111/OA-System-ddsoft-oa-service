package org.flowengine.topic.domain.model.topic.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260329-陈伟华-信息专题实体
 * 迁移自 jeespring-framework/special/Special.java
 */
@Data
@TableName("fe_topic_special")
public class TopicSpecial implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 专题名称 */
    private String name;

    /** 选项目录或URL */
    private String options;

    /** URL(当options为URL时) */
    private String optionsUrl;

    /** 目录 */
    private String catalogue;

    /** 自动生成的URL */
    private String url;

    /** 标签1 */
    private String labelOne;

    /** 标签2 */
    private String labelTwo;

    /** 标签3 */
    private String labelThree;

    /** 专题分类 */
    private String type;

    /** 专题封面 */
    private String cover;

    /** 专题横幅 */
    private String banner;

    /** 简介 */
    private String synopsis;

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
