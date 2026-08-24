package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 部门配置（默认部门 / 部门权限）
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_dept_scope_setting")
public class DeptScopeSetting implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String scopeType;
    private Long deptId;
    private String deptName;
    /** 1-本部门 2-本部门及下级 3-全部 */
    private String permissionLevel;
    private String isDefault;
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

    public static final String LEVEL_SELF = "1";
    public static final String LEVEL_SUB = "2";
    public static final String LEVEL_ALL = "3";
}