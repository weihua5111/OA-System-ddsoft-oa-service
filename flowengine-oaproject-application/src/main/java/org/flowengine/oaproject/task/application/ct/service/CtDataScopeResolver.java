package org.flowengine.oaproject.task.application.ct.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.dto.RoleDTO;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.domain.ct.repository.DataScope;
import org.flowengine.oaproject.task.domain.ct.repository.DeptScopeGateway;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 20261116-chenweihua：数据范围解析器（ct 重构 T0-05）
 *
 * <p>接宿主正式角色数据权限（sys_role.data_scope 经 LoginUser.roles 携带）：
 * 1=全部 / 2=自定义部门 / 3=本部门 / 4=本部门及以下 / 5=仅本人；多角色取最宽。
 * 与旧 OaTaskPermServiceImpl 同口径，但部门查询经 DeptScopeGateway 合规边界，
 * 应用层不再直注 Mapper（ArchUnit R4）。
 */
@Component
@RequiredArgsConstructor
public class CtDataScopeResolver {

    private final DeptScopeGateway deptScopeGateway;

    public DataScope resolveCurrent() {
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            // fail-closed：无登录态不给任何数据
            return DataScope.self(-1L);
        }
        if (LoginHelper.isSuperAdmin(userId)) {
            return DataScope.unrestricted();
        }
        LoginUser user = LoginHelper.getLoginUser();
        List<RoleDTO> roles = user == null ? null : user.getRoles();
        String kind = resolveKind(roles);
        if ("all".equals(kind)) {
            return DataScope.unrestricted();
        }
        List<Long> deptIds = resolveDeptIds(kind, user, roles);
        return new DataScope(false, userId, deptIds);
    }

    /** 多角色取最宽：all > deptAndChild > dept > custom > self */
    private String resolveKind(List<RoleDTO> roles) {
        if (roles == null || roles.isEmpty()) {
            return "self";
        }
        boolean hasChild = false;
        boolean hasDept = false;
        boolean hasCustom = false;
        for (RoleDTO role : roles) {
            String ds = role.getDataScope();
            if ("1".equals(ds)) {
                return "all";
            }
            if ("4".equals(ds)) {
                hasChild = true;
            } else if ("3".equals(ds)) {
                hasDept = true;
            } else if ("2".equals(ds)) {
                hasCustom = true;
            }
        }
        if (hasChild) {
            return "deptAndChild";
        }
        if (hasDept) {
            return "dept";
        }
        if (hasCustom) {
            return "custom";
        }
        return "self";
    }

    private List<Long> resolveDeptIds(String kind, LoginUser user, List<RoleDTO> roles) {
        Long deptId = user == null ? null : user.getDeptId();
        switch (kind) {
            case "deptAndChild":
                return deptScopeGateway.deptAndChildIds(deptId);
            case "dept":
                return deptId == null ? List.of() : List.of(deptId);
            case "custom": {
                Set<Long> ids = new HashSet<>();
                for (RoleDTO role : roles) {
                    if ("2".equals(role.getDataScope()) && role.getRoleId() != null) {
                        ids.addAll(deptScopeGateway.roleCustomDeptIds(role.getRoleId()));
                    }
                }
                return new ArrayList<>(ids);
            }
            default:
                return List.of();
        }
    }
}