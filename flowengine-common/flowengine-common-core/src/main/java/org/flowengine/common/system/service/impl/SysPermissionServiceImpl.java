package org.flowengine.common.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.system.service.ISysPermissionService;

import java.util.HashSet;
import java.util.Set;

/**
 * System permission service implementation (FlowEngine 桥接桩)
 *
 * <p>此类为 FlowEngine 系统的 Permission 服务桩实现，仅用于编译兼容性。
 * 实际的 Permission 服务由 flowengine-system 模块提供，本类不注册为 Spring Bean。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@RequiredArgsConstructor
public class SysPermissionServiceImpl implements ISysPermissionService {

    @Override
    public Set<String> selectMenuPermsByUserId(Long userId) {
        return new HashSet<>();
    }

    @Override
    public Set<String> selectRolePermsByUserId(Long userId) {
        return new HashSet<>();
    }

    @Override
    public boolean checkPerms(String perm) {
        return false;
    }

    @Override
    public boolean checkRolePerms(String roleKey) {
        return false;
    }
}
