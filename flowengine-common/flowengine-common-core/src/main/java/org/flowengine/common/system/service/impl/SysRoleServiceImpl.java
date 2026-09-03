package org.flowengine.common.system.service.impl;

import org.flowengine.common.system.domain.SysRole;
import org.flowengine.common.system.domain.bo.SysRoleBo;
import org.flowengine.common.system.service.ISysRoleService;

import java.util.List;

/**
 * System role service implementation (FlowEngine 桥接桩)
 *
 * <p>此类为 FlowEngine 系统的 Role 服务桩实现，仅用于编译兼容性。
 * 实际的 Role 服务由 flowengine-system 模块提供，本类不注册为 Spring Bean。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class SysRoleServiceImpl implements ISysRoleService {

    @Override
    public SysRole selectRoleById(Long roleId) {
        return null;
    }

    @Override
    public List<SysRole> selectRoleList(SysRoleBo role) {
        return List.of();
    }

    @Override
    public int insertRole(SysRole role) {
        return 0;
    }

    @Override
    public int updateRole(SysRole role) {
        return 0;
    }

    @Override
    public int deleteRoleById(Long roleId) {
        return 0;
    }
}
