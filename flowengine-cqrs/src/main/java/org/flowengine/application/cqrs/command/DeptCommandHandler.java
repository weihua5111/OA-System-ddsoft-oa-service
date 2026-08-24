package org.flowengine.application.cqrs.command;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.dept.CreateDeptCommand;
import org.flowengine.domain.cqrs.command.dept.UpdateDeptCommand;
import org.flowengine.domain.cqrs.command.dept.DeleteDeptCommand;
import org.flowengine.domain.cqrs.idempotent.IdempotentService;
import org.flowengine.domain.model.dept.aggregate.Dept;
import org.flowengine.domain.repository.dept.DeptRepository;
import org.flowengine.domain.event.DomainEventPublisher;
import org.flowengine.domain.event.DeptCreatedEvent;
import org.flowengine.domain.event.DeptUpdatedEvent;
import org.flowengine.domain.event.DeptDeletedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 部门命令处理器
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务106
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeptCommandHandler {

    private static final long IDEMPOTENT_TTL_SECONDS = 86400L;

    private final DeptRepository deptRepository;
    private final DomainEventPublisher eventPublisher;
    private final IdempotentService idempotentService;

    /**
     * 创建部门
     */
    @Transactional(rollbackFor = Exception.class)
    public CommandResult handle(CreateDeptCommand cmd) {
        if (!idempotentService.tryLock(cmd.getCommandId(), IDEMPOTENT_TTL_SECONDS)) {
            if (idempotentService.isProcessed(cmd.getCommandId())) {
                log.info("CQRS命令-创建部门-幂等命中: commandId={}", cmd.getCommandId());
                return CommandResult.ok("操作已完成（幂等）");
            }
            return CommandResult.fail("DEPT_000", "请求正在处理中，请勿重复提交");
        }

        try {
            log.info("CQRS命令-创建部门: deptName={}, parentId={}, operator={}",
                    cmd.getDeptName(), cmd.getParentId(), cmd.getOperatorUserId());

            // 1. 验证父部门存在
            if (cmd.getParentId() != null && cmd.getParentId() != 0L) {
                if (!deptRepository.existsById(cmd.getParentId())) {
                    return CommandResult.fail("DEPT_001", "父部门不存在");
                }
            }

            // 2. 验证名称唯一
            if (deptRepository.existsByName(cmd.getDeptName(),
                    cmd.getTenantId() != null ? cmd.getTenantId().toString() : null)) {
                return CommandResult.fail("DEPT_002", "部门名称已存在");
            }

            // 3. 创建领域对象
            Dept dept = new Dept();
            dept.setTenantId(cmd.getTenantId() != null ? cmd.getTenantId().toString() : null);
            dept.setDeptName(cmd.getDeptName());
            dept.setParentId(cmd.getParentId());
            dept.setOrderNum(cmd.getDeptSort());
            dept.setLeader(cmd.getLeader());
            dept.setPhone(cmd.getPhone());
            dept.setEmail(cmd.getEmail());
            dept.setCreateBy(String.valueOf(cmd.getOperatorUserId()));

            // 4. 保存
            Dept saved = deptRepository.save(dept);

            // 5. 发布事件
            publishDeptCreatedEvent(saved);

            idempotentService.markProcessed(cmd.getCommandId(), String.valueOf(saved.getId()), IDEMPOTENT_TTL_SECONDS);

            log.info("CQRS命令-创建部门成功: deptId={}", saved.getId());
            return CommandResult.ok("部门创建成功", saved.getId());

        } catch (IllegalStateException e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.warn("CQRS命令-创建部门业务异常: {}", e.getMessage());
            return CommandResult.fail("DEPT_BUSINESS_ERROR", e.getMessage());
        } catch (Exception e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.error("CQRS命令-创建部门系统异常", e);
            return CommandResult.fail("DEPT_SYSTEM_ERROR", "系统异常，请稍后重试");
        }
    }

    /**
     * 更新部门
     */
    @Transactional(rollbackFor = Exception.class)
    public CommandResult handle(UpdateDeptCommand cmd) {
        if (!idempotentService.tryLock(cmd.getCommandId(), IDEMPOTENT_TTL_SECONDS)) {
            if (idempotentService.isProcessed(cmd.getCommandId())) {
                log.info("CQRS命令-更新部门-幂等命中: commandId={}", cmd.getCommandId());
                return CommandResult.ok("操作已完成（幂等）");
            }
            return CommandResult.fail("DEPT_000", "请求正在处理中，请勿重复提交");
        }

        try {
            log.info("CQRS命令-更新部门: deptId={}, operator={}",
                    cmd.getDeptId(), cmd.getOperatorUserId());

            // 1. 查找部门
            Dept dept = deptRepository.findById(cmd.getDeptId())
                    .orElseThrow(() -> new IllegalStateException("部门不存在"));

            // 2. 更新基本信息
            if (cmd.getDeptName() != null) dept.setDeptName(cmd.getDeptName());
            if (cmd.getParentId() != null) dept.setParentId(cmd.getParentId());
            if (cmd.getDeptSort() != null) dept.setOrderNum(cmd.getDeptSort());
            if (cmd.getLeader() != null) dept.setLeader(cmd.getLeader());
            if (cmd.getPhone() != null) dept.setPhone(cmd.getPhone());
            if (cmd.getEmail() != null) dept.setEmail(cmd.getEmail());
            dept.setUpdateBy(String.valueOf(cmd.getOperatorUserId()));

            // 3. 保存
            Dept saved = deptRepository.save(dept);

            // 4. 发布事件
            publishDeptUpdatedEvent(saved);

            idempotentService.markProcessed(cmd.getCommandId(), String.valueOf(saved.getId()), IDEMPOTENT_TTL_SECONDS);

            log.info("CQRS命令-更新部门成功: deptId={}", saved.getId());
            return CommandResult.ok("部门更新成功", saved.getId());

        } catch (IllegalStateException e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.warn("CQRS命令-更新部门业务异常: {}", e.getMessage());
            return CommandResult.fail("DEPT_UPDATE_ERROR", e.getMessage());
        } catch (Exception e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.error("CQRS命令-更新部门系统异常", e);
            return CommandResult.fail("DEPT_SYSTEM_ERROR", "系统异常，请稍后重试");
        }
    }

    /**
     * 删除部门
     */
    @Transactional(rollbackFor = Exception.class)
    public CommandResult handle(DeleteDeptCommand cmd) {
        if (!idempotentService.tryLock(cmd.getCommandId(), IDEMPOTENT_TTL_SECONDS)) {
            if (idempotentService.isProcessed(cmd.getCommandId())) {
                log.info("CQRS命令-删除部门-幂等命中: commandId={}", cmd.getCommandId());
                return CommandResult.ok("操作已完成（幂等）");
            }
            return CommandResult.fail("DEPT_000", "请求正在处理中，请勿重复提交");
        }

        try {
            log.info("CQRS命令-删除部门: deptId={}, operator={}",
                    cmd.getDeptId(), cmd.getOperatorUserId());

            // 1. 查找部门
            Dept dept = deptRepository.findById(cmd.getDeptId())
                    .orElseThrow(() -> new IllegalStateException("部门不存在"));

            // 2. 不能删除顶级部门
            if (dept.getParentId() == null || dept.getParentId() == 0L) {
                return CommandResult.fail("DEPT_DELETE_FORBIDDEN", "不能删除根部门");
            }

            // 3. 检查是否有子部门
            if (deptRepository.hasChildren(cmd.getDeptId())) {
                return CommandResult.fail("DEPT_HAS_CHILDREN", "请先删除子部门");
            }

            // 4. 检查是否被用户引用
            if (deptRepository.isUsedByUsers(cmd.getDeptId())) {
                return CommandResult.fail("DEPT_IN_USE", "部门已被用户使用");
            }

            // 5. 执行删除
            dept.setDeleted(true);
            dept.setUpdateBy(String.valueOf(cmd.getOperatorUserId()));
            deptRepository.save(dept);

            // 6. 发布事件
            publishDeptDeletedEvent(dept.getId());

            idempotentService.markProcessed(cmd.getCommandId(), "deleted", IDEMPOTENT_TTL_SECONDS);

            log.info("CQRS命令-删除部门成功: deptId={}", cmd.getDeptId());
            return CommandResult.ok("部门删除成功");

        } catch (IllegalStateException e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.warn("CQRS命令-删除部门业务异常: {}", e.getMessage());
            return CommandResult.fail("DEPT_DELETE_ERROR", e.getMessage());
        } catch (Exception e) {
            idempotentService.releaseLock(cmd.getCommandId());
            log.error("CQRS命令-删除部门系统异常", e);
            return CommandResult.fail("DEPT_SYSTEM_ERROR", "系统异常，请稍后重试");
        }
    }

    // ==================== 内部方法 ====================

    private void publishDeptCreatedEvent(Dept dept) {
        try {
            eventPublisher.publish(DeptCreatedEvent.builder()
                    .source(dept)
                    .aggregateId(dept.getId())
                    .version(dept.getVersion())
                    .deptName(dept.getDeptName())
                    .parentId(dept.getParentId())
                    .ancestors(dept.getAncestors())
                    .deptSort(dept.getOrderNum())
                    .leader(dept.getLeader())
                    .phone(dept.getPhone())
                    .email(dept.getEmail())
                    .tenantId(dept.getTenantId() != null ? dept.getTenantId().toString() : null)
                    .createdBy(dept.getCreateBy())
                    .build());
        } catch (Exception e) {
            log.warn("发布部门创建事件失败: deptId={}", dept.getId(), e);
        }
    }

    private void publishDeptUpdatedEvent(Dept dept) {
        try {
            eventPublisher.publish(DeptUpdatedEvent.builder()
                    .source(dept)
                    .aggregateId(dept.getId())
                    .version(dept.getVersion())
                    .deptName(dept.getDeptName())
                    .parentId(dept.getParentId())
                    .ancestors(dept.getAncestors())
                    .build());
        } catch (Exception e) {
            log.warn("发布部门更新事件失败: deptId={}", dept.getId(), e);
        }
    }

    private void publishDeptDeletedEvent(Long deptId) {
        try {
            eventPublisher.publish(DeptDeletedEvent.builder()
                    .source(this)
                    .aggregateId(deptId)
                    .version(1L)
                    .build());
        } catch (Exception e) {
            log.warn("发布部门删除事件失败: deptId={}", deptId, e);
        }
    }
}
