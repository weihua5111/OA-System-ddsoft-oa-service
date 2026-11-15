package org.flowengine.oaproject.task.application.service.impl;

import org.flowengine.common.core.domain.dto.RoleDTO;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.TaskPermScopeVO;
import org.flowengine.oaproject.task.application.service.OaTaskPermService;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabDataScopeMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 任务权限服务实现（B-P4-04 → M4 正式数据权限模型）
 *
 * <p>20261115-chenweihua：数据范围改接宿主正式角色数据权限（sys_role.data_scope，
 * 经 LoginUser.roles 携带），替代原 role-key 字符串猜测：
 * 1=全部 / 2=自定义部门 / 3=本部门 / 4=本部门及以下 / 5=仅本人。
 * 多角色取最宽范围；敏感字段可见性跟随是否拥有全部数据权限。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskPermServiceImpl implements OaTaskPermService {

    /** MEMBER 缺省隐藏的敏感字段 */
    private static final List<String> SENSITIVE_FIELDS = List.of("cost", "actualHours", "project");

    private final CollabDataScopeMapper dataScopeMapper;

    public OaTaskPermServiceImpl(CollabDataScopeMapper dataScopeMapper) {
        this.dataScopeMapper = dataScopeMapper;
    }

    @Override
    public TaskPermScopeVO scopeOf(Long userId) {
        String kind = resolveKind();
        boolean privileged = "all".equals(kind);
        String role = privileged ? ROLE_LEADER : ROLE_MEMBER;
        if (isSuperAdmin()) {
            role = ROLE_SYSTEM;
        }
        return new TaskPermScopeVO(
                userId,
                role,
                kind,
                privileged ? List.of("all") : List.of(),
                privileged ? "all" : "self");
    }

    @Override
    public boolean canViewField(Long userId, String field) {
        if (field == null || field.isBlank()) {
            return true;
        }
        if ("all".equals(resolveKind())) {
            return true;
        }
        return !SENSITIVE_FIELDS.contains(field);
    }

    @Override
    public String roleOf(Long userId) {
        if (isSuperAdmin()) {
            return ROLE_SYSTEM;
        }
        return "all".equals(resolveKind()) ? ROLE_LEADER : ROLE_MEMBER;
    }

    @Override
    public List<Long> scopeDeptIds(Long userId) {
        LoginUser user = loginUser();
        if (user == null || isSuperAdmin()) {
            return List.of();
        }
        List<RoleDTO> roles = user.getRoles();
        if (roles == null || roles.isEmpty()) {
            return List.of();
        }
        String kind = resolveKind();
        switch (kind) {
            case "deptAndChild":
                return user.getDeptId() == null ? List.of() : dataScopeMapper.selectDeptAndChildIds(user.getDeptId());
            case "dept":
                return user.getDeptId() == null ? List.of() : List.of(user.getDeptId());
            case "custom": {
                Set<Long> ids = new HashSet<>();
                for (RoleDTO role : roles) {
                    if ("2".equals(role.getDataScope()) && role.getRoleId() != null) {
                        ids.addAll(dataScopeMapper.selectRoleCustomDeptIds(role.getRoleId()));
                    }
                }
                return new ArrayList<>(ids);
            }
            default:
                return List.of();
        }
    }

    /** 多角色取最宽数据范围：all > deptAndChild > dept > custom > self */
    private String resolveKind() {
        if (isSuperAdmin()) {
            return "all";
        }
        LoginUser user = loginUser();
        if (user == null || user.getRoles() == null || user.getRoles().isEmpty()) {
            return "self";
        }
        boolean hasChild = false;
        boolean hasDept = false;
        boolean hasCustom = false;
        for (RoleDTO role : user.getRoles()) {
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

    private boolean isSuperAdmin() {
        try {
            return LoginHelper.isSuperAdmin();
        } catch (Exception e) {
            return false;
        }
    }

    private LoginUser loginUser() {
        try {
            return LoginHelper.getLoginUser();
        } catch (Exception e) {
            return null;
        }
    }
}