package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户配置（默认用户 / 用户权限）
 * scopeType: default / permission
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_user_scope_setting")
public class UserScopeSetting implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String scopeType;
    private Long userId;
    private String userName;
    private Long deptId;
    private Long roleId;
    private String isEnabled;
    private Integer sort;
    private Long tenantId;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    public static final String SCOPE_DEFAULT = "default";
    public static final String SCOPE_PERMISSION = "permission";
}