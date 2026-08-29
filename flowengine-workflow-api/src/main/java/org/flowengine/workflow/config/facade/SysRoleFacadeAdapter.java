package org.flowengine.workflow.config.facade;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.system.mapper.SysUserRoleMapper;
import org.flowengine.system.service.ISysRoleService;
import org.flowengine.workflow.domain.service.UserResolveDomainService;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 系统角色门面适配器 —— 20260805-P0-fix (#20) 重写完整版。
 *
 * <p>原文件 2 个方法全是空实现。补齐：
 * <ul>
 *   <li>getUsersByRoleId → sys_user_role 关联表（SYS framework 已提供 selectUserIdsByRoleId）</li>
 *   <li>getStepSignUserIds → fe_wf_step_sign_user（取主办人 + 经办人）</li>
 * </ul>
 *
 * <p>性能：所有方法 try-catch 兜底，异常返回空集合。
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SysRoleFacadeAdapter implements UserResolveDomainService.SysRoleFacade {

    private final ISysRoleService sysRoleService;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final StepSignUserMapper stepSignUserMapper;

    @Override
    public List<String> getUsersByRoleId(String roleId) {
        if (roleId == null || roleId.isBlank()) {
            return Collections.emptyList();
        }
        try {
            Long numericRoleId = parseRoleId(roleId);
            if (numericRoleId == null) {
                return Collections.emptyList();
            }
            List<Long> userIds = sysUserRoleMapper.selectUserIdsByRoleId(numericRoleId);
            if (userIds == null || userIds.isEmpty()) {
                return Collections.emptyList();
            }
            return userIds.stream()
                    .map(String::valueOf)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[SysRoleFacade] getUsersByRoleId 失败: roleId={}, err={}", roleId, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public List<String> getStepSignUserIds(String instId, String stepId) {
        if (instId == null || instId.isBlank() || stepId == null || stepId.isBlank()) {
            return Collections.emptyList();
        }
        try {
            // 20260805-P0-fix (#20)：取 (instId, stepId) 下所有未删除的签字用户
            // user_type=1 主办人、user_type=2 经办人 都算"步骤用户"
            List<StepSignUserPO> signUsers = stepSignUserMapper.selectByInstIdAndStepId(instId, stepId);
            if (signUsers == null || signUsers.isEmpty()) {
                return Collections.emptyList();
            }
            return signUsers.stream()
                    .map(StepSignUserPO::getUserId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[SysRoleFacade] getStepSignUserIds 失败: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public List<String> getStepSignUserIdsByType(String instId, String stepId, Integer userType) {
        if (instId == null || instId.isBlank() || stepId == null || stepId.isBlank() || userType == null) {
            return Collections.emptyList();
        }
        try {
            // 20260805-P0-fix (#20)：按 user_type 精确过滤。
            // mapper 已 selectByInstIdAndStepIdAndUserType 走 (inst_id, step_id, user_type) 索引。
            List<StepSignUserPO> signUsers = stepSignUserMapper.selectByInstIdAndStepIdAndUserType(instId, stepId, userType);
            if (signUsers == null || signUsers.isEmpty()) {
                return Collections.emptyList();
            }
            return signUsers.stream()
                    .map(StepSignUserPO::getUserId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[SysRoleFacade] getStepSignUserIdsByType 失败: instId={}, stepId={}, userType={}, err={}",
                    instId, stepId, userType, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public java.util.Set<Integer> getStepSignUserTypes(String instId, String stepId) {
        if (instId == null || instId.isBlank() || stepId == null || stepId.isBlank()) {
            return Collections.emptySet();
        }
        try {
            // 20260807-fix (#6)：查询该步骤下所有记录的 user_type 去重集合
            // 用于判断是否为旧数据（全部 user_type=1）
            List<StepSignUserPO> signUsers = stepSignUserMapper.selectByInstIdAndStepId(instId, stepId);
            if (signUsers == null || signUsers.isEmpty()) {
                return Collections.emptySet();
            }
            return signUsers.stream()
                    .map(StepSignUserPO::getUserType)
                    .filter(Objects::nonNull)
                    .collect(java.util.stream.Collectors.toSet());
        } catch (Exception e) {
            log.warn("[SysRoleFacade] getStepSignUserTypes 失败: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage(), e);
            return Collections.emptySet();
        }
    }

    private Long parseRoleId(String roleId) {
        if (roleId == null || roleId.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(roleId);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
