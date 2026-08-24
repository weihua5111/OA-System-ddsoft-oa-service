package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 角色配置（默认角色 / 角色权限）
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_role_scope_setting")
public class RoleScopeSetting implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String scopeType;
    private Long roleId;
    private String roleName;
    /** all / dept / custom */
    private String permissionLevel;
    /** JSON 数组字符串 */
    private String scopeDeptIds;
    /** JSON 数组字符串 */
    private String scopeUserIds;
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