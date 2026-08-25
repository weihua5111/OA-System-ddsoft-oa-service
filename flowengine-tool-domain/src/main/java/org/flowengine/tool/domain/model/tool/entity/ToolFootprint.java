package org.flowengine.tool.domain.model.tool.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260329-陈伟华-浏览足迹实体
 * 迁移自 jeespring-framework/footprint/FootprintEntity.java
 */
@Data
@TableName("fe_tool_footprint")
public class ToolFootprint implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 用户ID */
    private String userId;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 类型 */
    private String type;

    /** 关联ID */
    private String refId;

    /** 关联类型 */
    private String refType;

    /** 访问URL */
    private String url;

    /** IP地址 */
    private String ip;

    /** 用户代理 */
    private String userAgent;

    /** 用户类型 */
    private String userType;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 删除标志（0:正常, 1:删除） */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}
