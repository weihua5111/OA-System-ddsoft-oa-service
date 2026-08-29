package org.flowengine.common.system.service;

import org.flowengine.common.system.domain.SysRole;
import org.flowengine.common.system.domain.bo.SysRoleBo;

import java.util.List;

public interface ISysRoleService {

    SysRole selectRoleById(Long roleId);

    List<SysRole> selectRoleList(SysRoleBo role);

    int insertRole(SysRole role);

    int updateRole(SysRole role);

    int deleteRoleById(Long roleId);
}
