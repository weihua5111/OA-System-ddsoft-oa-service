package org.flowengine.dynamic.infrastructure.dynamic.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-动态按钮配置实体
 */
@Data
@TableName("fe_dynamic_button")
public class FeDynamicButtonPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 表标识 */
    private String tableSign;

    /** 按钮名称 */
    private String buttonName;

    /** 按钮编码 */
    private String buttonCode;

    /** 按钮类型 */
    private String buttonType;

    /** 按钮图标 */
    private String buttonIcon;

    /** 排序 */
    private Integer sortOrder;

    /** 是否启用 */
    private Integer isEnabled;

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
}
