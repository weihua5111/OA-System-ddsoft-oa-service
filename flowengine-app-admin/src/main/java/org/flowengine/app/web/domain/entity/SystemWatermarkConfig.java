package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统水印配置实体
 *
 * @author 陈伟华
 */
@Data
@TableName("system_watermark_config")
public class SystemWatermarkConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    /** 配置键 */
    private String configKey;

    /** 生效用户 */
    private String effectiveUser;

    /** 生效部门 */
    @TableField("effective_dept")
    private String effectiveDepartment;

    /** 生效角色 */
    private String effectiveRole;

    /** 是否启用 */
    private Integer enabled;

    /** 是否默认 */
    private Integer isDefault;

    /** 水印内容JSON */
    private String content;

    /** 字体颜色 */
    private String fontColor;

    /** 字体大小 */
    private Integer fontSize;

    /** 字体粗细 */
    private String fontWeight;

    /** 字体系列 */
    private String fontFamily;

    /** 层级 */
    private Integer zIndex;

    /** 旋转角度 */
    private Double rotate;

    /** 水平间距 */
    private Integer gapX;

    /** 垂直间距 */
    private Integer gapY;

    /** X偏移 */
    private Integer offsetX;

    /** Y偏移 */
    private Integer offsetY;

    /** 水印宽度 */
    private Integer width;

    /** 水印高度 */
    private Integer height;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;
}
