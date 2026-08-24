package org.flowengine.application.cqrs.command;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.user.CreateUserCommand;
import org.flowengine.domain.cqrs.command.user.UpdateUserCommand;
import org.flowengine.domain.cqrs.command.user.DeleteUserCommand;
import org.flowengine.domain.cqrs.idempotent.IdempotentService;
import org.flowengine.domain.model.user.aggregate.User;
import org.flowengine.domain.model.user.value.UserGender;
import org.flowengine.domain.repository.user.UserRepository;
import org.flowengine.domain.service.user.UserDomainService;
import org.flowengine.domain.event.DomainEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户命令处理器
 * <p>
 * 职责：处理所有用户写操作（创建、更新、删除）。
 * 命令处理完成后发布领域事件，由事件监听器同步到读模型。
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务106
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserCommandHandler {

    private static final long IDEMPOTENT_TTL_SECONDS = 86400L; // 24小时

    private final UserRepository userRepository;
    private final UserDomainService userDomainService;
    private final DomainEventPublisher eventPublisher;
    private final IdempotentService idempotentService;

    // ==================== 创建用户 ====================

    @Transactional(rollbackFor = Exception.class)
    public CommandResult handle(CreateUserCommand cmd) {
        // 0. 幂等校验
        if (!idempotentService.tryLock(cmd.getCommandId(), IDEMPOTENT_TTL_SECONDS)) {
            if (idempotentService.isProcessed(cmd.getCommandId())) {
                log.info("CQRS命令-创建用户-幂等命中（重复请求）: commandId={}", cmd.getCommandId());
                return CommandResult.ok("操作已完成（幂等）");
            }
            return CommandResult.fail("USER_000", "请求正在处理中，请勿重复提交");
        }

        try {
            if (log.isInfoEnabled()) {
                log.info("CQRS命令-创建用户: userName={}, operator={}",
                        cmd.getUserName(), cmd.getOperatorUserId());
            }

            // 1. 验证唯一性
            if (userRepository.existsByUserName(cmd.getUserName(), null)) {
                return CommandResult.fail("USER_001", "用户名已存在");
            }
            if (cmd.getPhonenumber() != null && !cmd.getPhonenumber().isEmpty()
                    && userRepository.existsByPhone(cmd.getPhonenumber(), null)) {
                return CommandResult.fail("USER_002", "手机号已被使用");
            }
            if (cmd.getEmail() != null && !cmd.getEmail().isEmpty()
                    && userRepository.existsByEmail(cmd.getEmail(), null)) {
                return CommandResult.fail("USER_003", "邮箱已被使用");
            }

            // 2. 创建领域对象
            User user = userDomainService.createUser(
                    cmd.getUserName(),
                    cmd.getNickName(),
                    cmd.getEmail(),
                    cmd.getPhonenumber(),
                    cmd.getPassword(),
                    cmd.getTenantId() != null ? cmd.getTenantId().toString() : null,
                    cmd.getDeptId(),
                    cmd.getOperatorUserId()
            );

            // 3. 保存
            User saved = userRepository.save(user);

            // 4. 发布领域事件（由事件监听器异步同步到 ReadModel）
            publishUserCreatedEvent(saved);

            if (log.isInfoEnabled()) {
                log.info("CQRS命令-创建用户成功: userId={}", saved.getId());
            }

            // 保存幂等结果
            idempotentService.markProcessed(cmd.getCommandId(), String.valueOf(saved.getId()), IDEMPOTENT_TTL_SECONDS);

            return CommandResult.ok("用户创建成功", saved.getId());

        } catch (IllegalStateException e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.warn("CQRS命令-创建用户业务异常: {}", e.getMessage());
            return CommandResult.fail("USER_BUSINESS_ERROR", e.getMessage());
        } catch (Exception e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.error("CQRS命令-创建用户系统异常", e);
            return CommandResult.fail("USER_SYSTEM_ERROR", "系统异常，请稍后重试");
        }
    }

    // ==================== 更新用户 ====================

    @Transactional(rollbackFor = Exception.class)
    public CommandResult handle(UpdateUserCommand cmd) {
        // 幂等校验
        if (!idempotentService.tryLock(cmd.getCommandId(), IDEMPOTENT_TTL_SECONDS)) {
            if (idempotentService.isProcessed(cmd.getCommandId())) {
                log.info("CQRS命令-更新用户-幂等命中: commandId={}", cmd.getCommandId());
                return CommandResult.ok("操作已完成（幂等）");
            }
            return CommandResult.fail("USER_000", "请求正在处理中，请勿重复提交");
        }

        try {
            if (log.isInfoEnabled()) {
                log.info("CQRS命令-更新用户: userId={}, operator={}",
                        cmd.getUserId(), cmd.getOperatorUserId());
            }

            // 1. 查找用户
            User user = userRepository.findById(cmd.getUserId())
                    .orElseThrow(() -> new IllegalStateException("用户不存在"));

            // 2. 更新基本信息
            if (cmd.getNickName() != null) user.setNickName(cmd.getNickName());
            if (cmd.getEmail() != null) user.setEmail(cmd.getEmail());
            if (cmd.getPhonenumber() != null) user.setPhonenumber(cmd.getPhonenumber());
            if (cmd.getGender() != null && !cmd.getGender().isEmpty()) {
                try {
                    user.setGender(UserGender.valueOf(cmd.getGender().toUpperCase()));
                } catch (IllegalArgumentException e) {
                    log.debug("用户性别枚举值无效，使用默认值UNKNOWN: gender={}", cmd.getGender());
                    user.setGender(UserGender.UNKNOWN);
                }
            }
            user.setUpdateBy(String.valueOf(cmd.getOperatorUserId()));

            // 3. 更新部门
            if (cmd.getDeptId() != null) {
                user.setDeptId(cmd.getDeptId());
            }

            // 4. 保存
            User saved = userRepository.save(user);

            // 5. 发布事件
            publishUserUpdatedEvent(saved);

            if (log.isInfoEnabled()) {
                log.info("CQRS命令-更新用户成功: userId={}", saved.getId());
            }

            idempotentService.markProcessed(cmd.getCommandId(), String.valueOf(saved.getId()), IDEMPOTENT_TTL_SECONDS);

            return CommandResult.ok("用户更新成功", saved.getId());

        } catch (IllegalStateException e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.warn("CQRS命令-更新用户业务异常: {}", e.getMessage());
            return CommandResult.fail("USER_UPDATE_ERROR", e.getMessage());
        } catch (Exception e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.error("CQRS命令-更新用户系统异常", e);
            return CommandResult.fail("USER_SYSTEM_ERROR", "系统异常，请稍后重试");
        }
    }

    // ==================== 删除用户 ====================

    @Transactional(rollbackFor = Exception.class)
    public CommandResult handle(DeleteUserCommand cmd) {
        // 幂等校验
        if (!idempotentService.tryLock(cmd.getCommandId(), IDEMPOTENT_TTL_SECONDS)) {
            if (idempotentService.isProcessed(cmd.getCommandId())) {
                log.info("CQRS命令-删除用户-幂等命中: commandId={}", cmd.getCommandId());
                return CommandResult.ok("操作已完成（幂等）");
            }
            return CommandResult.fail("USER_000", "请求正在处理中，请勿重复提交");
        }

        try {
            if (log.isInfoEnabled()) {
                log.info("CQRS命令-删除用户: userId={}, operator={}",
                        cmd.getUserId(), cmd.getOperatorUserId());
            }

            // 1. 查找用户
            User user = userRepository.findById(cmd.getUserId())
                    .orElseThrow(() -> new IllegalStateException("用户不存在"));

            // 2. 不能删除超级管理员
            if ("1".equals(user.getUserType()) || "admin".equalsIgnoreCase(user.getUserName())) {
                return CommandResult.fail("USER_DELETE_FORBIDDEN", "不能删除超级管理员");
            }

            // 3. 执行删除
            user.setDeleted(true);
            user.setUpdateBy(String.valueOf(cmd.getOperatorUserId()));
            userRepository.save(user);

            // 4. 发布事件
            publishUserDeletedEvent(user.getId());

            if (log.isInfoEnabled()) {
                log.info("CQRS命令-删除用户成功: userId={}", cmd.getUserId());
            }

            idempotentService.markProcessed(cmd.getCommandId(), "deleted", IDEMPOTENT_TTL_SECONDS);

            return CommandResult.ok("用户删除成功");

        } catch (IllegalStateException e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.warn("CQRS命令-删除用户业务异常: {}", e.getMessage());
            return CommandResult.fail("USER_DELETE_ERROR", e.getMessage());
        } catch (Exception e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.error("CQRS命令-删除用户系统异常", e);
            return CommandResult.fail("USER_SYSTEM_ERROR", "系统异常，请稍后重试");
        }
    }

    // ==================== 内部方法 ====================

    private void publishUserCreatedEvent(User user) {
        try {
            var event = org.flowengine.domain.event.UserCreatedEvent.builder()
                    .source(user)
                    .aggregateId(user.getId())
                    .version(1L)
                    .userName(user.getUserName())
                    .nickName(user.getNickName())
                    .deptId(user.getDeptId())
                    .tenantId(user.getTenantId() != null ? user.getTenantId().toString() : null)
                    .build();
            eventPublisher.publish(event);
        } catch (Exception e) {
            log.warn("发布用户创建事件失败，不影响主流程: userId={}", user.getId(), e);
        }
    }

    private void publishUserUpdatedEvent(User user) {
        try {
            var event = org.flowengine.domain.event.UserUpdatedEvent.builder()
                    .source(user)
                    .aggregateId(user.getId())
                    .version(1L)
                    .userName(user.getUserName())
                    .nickName(user.getNickName())
                    .deptId(user.getDeptId())
                    .tenantId(user.getTenantId() != null ? user.getTenantId().toString() : null)
                    .build();
            eventPublisher.publish(event);
        } catch (Exception e) {
            log.warn("发布用户更新事件失败，不影响主流程: userId={}", user.getId(), e);
        }
    }

    private void publishUserDeletedEvent(Long userId) {
        try {
            var event = org.flowengine.domain.event.UserDeletedEvent.builder()
                    .source(this)
                    .aggregateId(userId)
                    .version(1L)
                    .build();
            eventPublisher.publish(event);
        } catch (Exception e) {
            log.warn("发布用户删除事件失败，不影响主流程: userId={}", userId, e);
        }
    }
}