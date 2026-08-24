package org.flowengine.system.service;

import org.flowengine.system.domain.SysRole;
import org.flowengine.system.domain.bo.SysRoleBo;

import java.util.List;

public interface ISysRoleService {

    SysRole selectRoleById(Long roleId);

    List<SysRole> selectRoleList(SysRoleBo role);

    int insertRole(SysRole role);

    int updateRole(SysRole role);

    int deleteRoleById(Long roleId);
}
