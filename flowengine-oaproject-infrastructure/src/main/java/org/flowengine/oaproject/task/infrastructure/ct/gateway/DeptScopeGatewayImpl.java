package org.flowengine.oaproject.task.infrastructure.ct.gateway;

import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.repository.DeptScopeGateway;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtDeptScopeMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 20261116-chenweihua：部门范围网关实现（ct 重构 T0-05）
 */
@Component
@RequiredArgsConstructor
public class DeptScopeGatewayImpl implements DeptScopeGateway {

    private final CtDeptScopeMapper mapper;

    @Override
    public List<Long> deptAndChildIds(Long deptId) {
        if (deptId == null) {
            return List.of();
        }
        return mapper.selectDeptAndChildIds(deptId);
    }

    @Override
    public List<Long> roleCustomDeptIds(Long roleId) {
        if (roleId == null) {
            return List.of();
        }
        return mapper.selectRoleCustomDeptIds(roleId);
    }
}