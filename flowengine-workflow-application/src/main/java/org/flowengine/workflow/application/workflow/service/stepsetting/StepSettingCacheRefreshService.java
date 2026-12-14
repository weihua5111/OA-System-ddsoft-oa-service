package org.flowengine.workflow.application.workflow.service.stepsetting;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.event.StepSettingChangedEvent;
import org.flowengine.workflow.application.workflow.service.ProcIdVersionResolver;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 流程提交后立即刷新步骤配置缓存。
 *
 * <p>开发时间：2026-12-13</p>
 *
 * <h3>为什么需要</h3>
 * <p>步骤配置有两层缓存：
 * <ul>
 *   <li>Redis 单步缓存 {@code workflow:cache:step:{modelId}:{procVersion}:{stepId}}（TTL 60s），
 *       由 {@link StepSettingCacheService#get} / {@link StepSettingCacheService#put} 读写；</li>
 *   <li>本机「详情页布局配置」缓存（TTL 120s），由 {@code ProcessInstanceConfigService} 聚合后写入，
 *       详情页每次打开都会命中它。</li>
 * </ul>
 * 流程一旦提交，实例会流转到下一步、下一个人打开详情页；此时若配置在提交前后被改过
 * （或本机/他机缓存里还留着旧值），下一个办理人看到的按钮、表单、显示开关就可能是旧的，
 * 只能等 TTL 过期。提交是这个业务动作的天然边界，所以在这里把缓存立刻清掉。</p>
 *
 * <h3>口径</h3>
 * <ul>
 *   <li><b>只清配置缓存，绝不缓存也不清理任何表单数据</b>：表单数据（fd_* 物理业务表）始终直读数据库，
 *       不进任何缓存层；本类不触碰表单数据读写路径。</li>
 *   <li>失效粒度：Redis 按 (modelId, procVersion) 整版本 SCAN 删除；本机布局缓存整体清空
 *       （理由与 {@link StepSettingCacheService#clearLayouts()} 一致：key 里的 modelId 有数字 ID 与
 *       {@code model_xxx} 两种形态，精确删容易漏）。</li>
 *   <li>集群：发布 {@link StepSettingChangedEvent}，由 API 层的
 *       {@code StepSettingChangeStreamController} 广播到其他实例，其他实例收到后同样按版本失效 + 清布局缓存。
 *       前端收到 SSE change 只会做一次「远程时间戳比对」，配置没变就不会重载，不会打断正在编辑的人。</li>
 *   <li>时机：注册在事务 AFTER_COMMIT，回滚时不做任何事——避免提交失败却把缓存清了，
 *       更避免「事务未提交、缓存已清」导致别的请求回源读到旧值又写回缓存。</li>
 *   <li>可用性：任何异常只记日志，绝不影响提交主链路；最坏情况由 TTL 兜底。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepSettingCacheRefreshService {

    private final InstInfoRepository instInfoRepository;
    private final StepSettingCacheService stepSettingCacheService;

    /** 可选注入：非 Spring 环境（单元测试 / 手动 new）下为 null，此时只做本机失效。 */
    @Autowired(required = false)
    private ApplicationEventPublisher applicationEventPublisher;

    /**
     * 按任务 ID 刷新该任务所属实例的步骤配置缓存（提交入口用）。
     *
     * @param taskId 本次提交的任务 ID
     */
    public void refreshAfterCommitByTaskId(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            return;
        }
        InstInfo inst;
        try {
            inst = instInfoRepository.findNotDeletedByTaskId(taskId).orElse(null);
        } catch (Exception e) {
            log.warn("[StepSettingCache] 提交后刷新跳过（查实例失败，TTL 兜底）: taskId={}, err={}", taskId, e.getMessage());
            return;
        }
        if (inst == null) {
            log.debug("[StepSettingCache] 提交后刷新跳过（按 taskId 查不到实例）: taskId={}", taskId);
            return;
        }
        refreshAfterCommit(inst);
    }

    /**
     * 按实例 ID 刷新步骤配置缓存。
     *
     * @param instId 流程实例 ID
     */
    public void refreshAfterCommitByInstId(String instId) {
        if (instId == null || instId.isBlank()) {
            return;
        }
        InstInfo inst;
        try {
            inst = instInfoRepository.findByInstId(instId).orElse(null);
        } catch (Exception e) {
            log.warn("[StepSettingCache] 提交后刷新跳过（查实例失败，TTL 兜底）: instId={}, err={}", instId, e.getMessage());
            return;
        }
        if (inst == null) {
            log.debug("[StepSettingCache] 提交后刷新跳过（按 instId 查不到实例）: instId={}", instId);
            return;
        }
        refreshAfterCommit(inst);
    }

    /** 解析 modelId / 版本号并在事务提交后执行失效动作。 */
    private void refreshAfterCommit(InstInfo inst) {
        String modelId = resolveModelId(inst);
        Integer procVersion = ProcIdVersionResolver.parseFromProcId(inst.getProcId());
        if (modelId == null || modelId.isBlank() || procVersion == null) {
            log.warn("[StepSettingCache] 提交后刷新跳过（modelId/版本解析不出，TTL 兜底）: instId={}, modelId={}, procId={}",
                    inst.getInstId(), modelId, inst.getProcId());
            return;
        }
        // procId 前缀形态（model_xxx）也要清一次：读路径可能用 modelKey 而不是数字 modelId 拼 key
        String procKey = procIdPrefix(inst.getProcId());

        Runnable action = () -> {
            int deleted = 0;
            try {
                deleted = stepSettingCacheService.evictVersion(modelId, procVersion);
                if (procKey != null && !procKey.equals(modelId)) {
                    deleted += stepSettingCacheService.evictVersion(procKey, procVersion);
                }
            } catch (Exception e) {
                log.warn("[StepSettingCache] 提交后按版本失效失败（TTL 兜底）: modelId={}, procVersion={}, err={}",
                        modelId, procVersion, e.getMessage());
            }
            try {
                stepSettingCacheService.clearLayouts();
            } catch (Exception e) {
                log.warn("[StepSettingCache] 提交后清布局缓存失败（TTL 兜底）: modelId={}, err={}", modelId, e.getMessage());
            }
            publish(modelId, procVersion);
            log.info("[StepSettingCache] 提交后已刷新步骤配置缓存: modelId={}, procVersion={}, redisKeys={}",
                    modelId, procVersion, deleted);
        };

        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            // 非事务上下文（单元测试 / 手动调用）→ 立即执行，不让失效被漏掉
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    /** 发布变更事件，让集群其他实例同样失效缓存；失败只记日志。 */
    private void publish(String modelId, Integer procVersion) {
        if (applicationEventPublisher == null) {
            return;
        }
        try {
            applicationEventPublisher.publishEvent(StepSettingChangedEvent.of(modelId, procVersion));
        } catch (Exception e) {
            log.warn("[StepSettingCache] 提交后发布变更事件失败（他机靠 TTL 兜底）: modelId={}, err={}", modelId, e.getMessage());
        }
    }

    /** 与 ProcessInstanceConfigService#resolveModelId 同口径：优先数字 modelid，其次 procId 首段。 */
    private static String resolveModelId(InstInfo inst) {
        if (inst.getModelid() != null && !inst.getModelid().isBlank() && !inst.getModelid().contains(":")) {
            return inst.getModelid();
        }
        if (inst.getProcId() != null && inst.getProcId().contains(":")) {
            return inst.getProcId().split(":")[0];
        }
        return inst.getProcId();
    }

    /** procId 形如 {modelKey}:{version}:{deploymentId} 时取 modelKey，否则返回 null。 */
    private static String procIdPrefix(String procId) {
        if (procId == null || !procId.contains(":")) {
            return null;
        }
        String prefix = procId.split(":")[0];
        return prefix.isBlank() ? null : prefix;
    }
}
