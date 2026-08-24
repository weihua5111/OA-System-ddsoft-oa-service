package org.flowengine.common.core.domain.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 角色
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@NoArgsConstructor
public class RoleDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 角色ID
     */
    private Long roleId;

    /**
     * 角色名称
     */
    private String roleName;

    /**
     * 角色权限
     */
    private String roleKey;

    /**
     * 角色排序
     */
    private Integer roleSort;

    /**
     * 数据范围（1=全部数据权限 2=自定数据权限 3=本部门数据权限 4=本部门及以下数据权限 5=仅本人数据权限）
     */
    private String dataScope;

    /**
     * 菜单树选择项是否关联显示（0=父子不互相关联显示 1=父子互相关联显示）
     */
    private Boolean menuCheckStrictly;

    /**
     * 部门树选择项是否关联显示（0=父子不互相关联显示 1=父子互相关联显示）
     */
    private Boolean deptCheckStrictly;

    /**
     * 角色状态（0正常 1停用）
     */
    private String status;

}
