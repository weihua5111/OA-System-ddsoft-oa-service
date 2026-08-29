package org.flowengine.oaproject.task.application.service.impl;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.TaskPermScopeVO;
import org.flowengine.oaproject.task.application.service.OaTaskPermService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * 任务权限服务实现（B-P4-04）
 *
 * <p>默认矩阵（与前端 usePerms 一致）：
 * - SYSTEM/LEADER：数据范围 all，可见全部敏感字段，评论全可见；
 * - MEMBER：数据范围 self，隐藏成本/工时/项目字段，评论仅本人可见。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskPermServiceImpl implements OaTaskPermService {

    /** MEMBER 缺省隐藏的敏感字段 */
    private static final List<String> SENSITIVE_FIELDS =
            List.of("cost", "actualHours", "project");

    @Override
    public TaskPermScopeVO scopeOf(Long userId) {
        String role = roleOf(userId);
        boolean privileged = ROLE_SYSTEM.equals(role) || ROLE_LEADER.equals(role);
        return new TaskPermScopeVO(
                userId,
                role,
                privileged ? "all" : "self",
                privileged ? List.of("all") : List.of("cost", "project"),
                privileged ? "all" : "self");
    }

    @Override
    public boolean canViewField(Long userId, String field) {
        if (field == null || field.isBlank()) {
            return true;
        }
        String role = roleOf(userId);
        if (ROLE_SYSTEM.equals(role) || ROLE_LEADER.equals(role)) {
            return true;
        }
        return !SENSITIVE_FIELDS.contains(field);
    }

    @Override
    public String roleOf(Long userId) {
        // 角色判定基于当前登录令牌（与调用方为同一人）：
        // 1. 内置超级管理员 → SYSTEM；
        // 2. 登录角色集(rolePermission=角色 key)中含 leader/manager/admin 之一 → LEADER；
        // 3. 其余 → MEMBER（最低权限）。
        // 相比旧的"读会话 role 属性"，此处对接真实 RBAC 数据，scopeOf/canViewField 才真正生效。
        try {
            if (LoginHelper.isSuperAdmin()) {
                return ROLE_SYSTEM;
            }
            Set<String> roles = LoginHelper.getLoginUser().getRolePermission();
            if (roles != null) {
                for (String role : roles) {
                    if (role != null) {
                        String lr = role.toLowerCase();
                        if (lr.contains("leader") || lr.contains("manager") || lr.contains("admin")) {
                            return ROLE_LEADER;
                        }
                    }
                }
            }
        } catch (Exception ignore) {
            // 会话异常按最低权限处理
        }
        return ROLE_MEMBER;
    }
}