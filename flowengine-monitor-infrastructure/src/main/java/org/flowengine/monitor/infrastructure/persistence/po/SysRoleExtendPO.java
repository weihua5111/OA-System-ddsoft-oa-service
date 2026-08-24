package org.flowengine.monitor.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色扩展持久化对象
 * @author ChenWeihua
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_role_extend")
public class SysRoleExtendPO extends SysBaseEntityPO {

    /** 扩展ID */
    @TableId(value = "extend_id", type = IdType.AUTO)
    private Long extendId;

    /** 角色ID */
    @TableField("role_id")
    private Long roleId;

    /** 权限类型 */
    @TableField("role_type")
    private String roleType;

    /** 所属机构ID */
    @TableField("office_id")
    private Long officeId;

    /** 所属机构名称 */
    @TableField("office_name")
    private String officeName;

    /** 是否系统数据 */
    @TableField("sys_data")
    private Boolean sysData;

    /** 原角色名称 */
    @TableField("old_name")
    private String oldName;

    /** 原英文名称 */
    @TableField("old_enname")
    private String oldEnname;
}
