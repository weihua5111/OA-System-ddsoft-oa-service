package org.flowengine.config;

import org.flowengine.audit.application.ai.AuditAiIdentityResolver;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.service.ISysPermissionService;
import org.flowengine.system.service.ISysUserService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;

/**
 * 审计 AI 工具身份解析装配：按能力上下文携带的用户 ID 查询菜单权限与账号名，
 * 覆盖嵌入令牌线程与审批代执行线程没有 Sa-Token 登录上下文的场景。
 */
@Configuration
public class AuditAiIdentityConfig {

    @Bean
    public AuditAiIdentityResolver auditAiIdentityResolver(ISysPermissionService permissionService,
                                                           ISysUserService userService) {
        return new AuditAiIdentityResolver() {
            @Override
            public boolean hasPermission(Long userId, String permission) {
                if (userId == null || permission == null || permission.isBlank()) {
                    return false;
                }
                Set<String> permissions = permissionService.getMenuPermission(userId);
                return permissions != null
                        && (permissions.contains("*:*:*") || permissions.contains(permission));
            }

            @Override
            public String username(Long userId) {
                if (userId == null) {
                    return null;
                }
                SysUserVo user = userService.selectUserById(userId);
                return user == null ? null : user.getUserName();
            }
        };
    }
}