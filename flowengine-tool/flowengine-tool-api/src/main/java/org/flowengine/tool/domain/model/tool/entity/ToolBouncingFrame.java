package org.flowengine.tool.domain.model.tool.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260329-陈伟华-弹窗实体
 * 迁移自 jeespring-framework/bouncingFrame/BouncingFrame.java
 */
@Data
@TableName("fe_tool_bouncing_frame")
public class ToolBouncingFrame implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 弹窗名称 */
    private String name;

    /** 弹窗标题 */
    private String title;

    /** 弹窗内容 */
    private String content;

    /** 内容类型（0:文本 1:HTML 2:URL） */
    private String contentType;

    /** 显示规则（0:每天 1:每周 2:每月 3:每季度） */
    private String showRule;

    /** 显示时间点 */
    private String showTime;

    /** 背景颜色 */
    private String bgColor;

    /** 宽度 */
    private Integer width;

    /** 高度 */
    private Integer height;

    /** 状态（0:禁用 1:启用） */
    private String status;

    /** 弹窗位置 */
    private String position;

    /** 显示间隔（分钟） */
    private Integer interval;

    /** 有效期开始 */
    private LocalDateTime startTime;

    /** 有效期结束 */
    private LocalDateTime endTime;

    /** 排序 */
    private Integer sort;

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
