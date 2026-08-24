package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 图标收藏实体
 */
@Data
@Accessors(chain = true)
@TableName("sys_icon_collection")
public class SysIconCollection implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 收藏ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 图标ID */
    private Long iconId;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 租户ID */
    private Long tenantId;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志：0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    /** 备注 */
    private String remark;
}

