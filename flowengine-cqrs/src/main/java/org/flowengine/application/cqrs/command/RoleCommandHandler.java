package org.flowengine.application.cqrs.command;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.role.CreateRoleCommand;
import org.flowengine.domain.cqrs.idempotent.IdempotentService;
import org.flowengine.domain.model.role.aggregate.Role;
import org.flowengine.domain.repository.role.RoleRepository;
import org.flowengine.domain.service.role.RoleDomainService;
import org.flowengine.domain.event.DomainEventPublisher;
import org.flowengine.domain.event.RoleCreatedEvent;
import org.flowengine.domain.event.RoleUpdatedEvent;
import org.flowengine.domain.event.RoleDeletedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 角色命令处理器
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务106/110
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RoleCommandHandler {

    private static final long IDEMPOTENT_TTL_SECONDS = 86400L;

    private final RoleRepository roleRepository;
    private final RoleDomainService roleDomainService;
    private final DomainEventPublisher eventPublisher;
    private final IdempotentService idempotentService;

    /**
     * 创建角色
     */
    @Transactional(rollbackFor = Exception.class)
    public CommandResult handle(CreateRoleCommand cmd) {
        if (!idempotentService.tryLock(cmd.getCommandId(), IDEMPOTENT_TTL_SECONDS)) {
            if (idempotentService.isProcessed(cmd.getCommandId())) {
                log.info("CQRS命令-创建角色-幂等命中: commandId={}", cmd.getCommandId());
                return CommandResult.ok("操作已完成（幂等）");
            }
            return CommandResult.fail("ROLE_000", "请求正在处理中，请勿重复提交");
        }

        try {
            log.info("CQRS命令-创建角色: roleName={}, operator={}",
                    cmd.getRoleName(), cmd.getOperatorUserId());

            // 验证唯一性
            if (roleRepository.existsByRoleKey(cmd.getRoleKey(), null)) {
                return CommandResult.fail("ROLE_001", "角色key已存在");
            }
            if (roleRepository.existsByRoleName(cmd.getRoleName(), null)) {
                return CommandResult.fail("ROLE_002", "角色名称已存在");
            }

            Role role = new Role();
            role.setTenantId(cmd.getTenantId() != null ? cmd.getTenantId().toString() : null);
            role.setRoleName(cmd.getRoleName());
            role.setRoleKey(cmd.getRoleKey());
            role.setRoleSort(cmd.getRoleSort());
            role.setCreateBy(String.valueOf(cmd.getOperatorUserId()));

            Role saved = roleRepository.save(role);

            publishRoleCreatedEvent(saved);

            idempotentService.markProcessed(cmd.getCommandId(), String.valueOf(saved.getId()), IDEMPOTENT_TTL_SECONDS);

            log.info("CQRS命令-创建角色成功: roleId={}", saved.getId());
            return CommandResult.ok("角色创建成功", saved.getId());

        } catch (IllegalStateException e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.warn("CQRS命令-创建角色业务异常: {}", e.getMessage());
            return CommandResult.fail("ROLE_BUSINESS_ERROR", e.getMessage());
        } catch (Exception e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.error("CQRS命令-创建角色系统异常", e);
            return CommandResult.fail("ROLE_SYSTEM_ERROR", "系统异常，请稍后重试");
        }
    }

    private void publishRoleCreatedEvent(Role role) {
        try {
            eventPublisher.publish(RoleCreatedEvent.builder()
                    .source(role)
                    .aggregateId(role.getId())
                    .version(1L)
                    .roleName(role.getRoleName())
                    .roleKey(role.getRoleKey())
                    .tenantId(role.getTenantId() != null ? role.getTenantId().toString() : null)
                    .build());
        } catch (Exception e) {
            log.warn("发布角色创建事件失败: roleId={}", role.getId(), e);
        }
    }
}
