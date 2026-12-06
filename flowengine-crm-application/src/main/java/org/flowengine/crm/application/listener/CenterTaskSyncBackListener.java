package org.flowengine.crm.application.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.event.TaskSyncBackEvent;
import org.flowengine.crm.application.service.TaskApplicationService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 任务中心回写 CRM 监听器（20261130-chenweihua，20261206 调整）。
 *
 * <p>20261206-chenweihua：CRM 任务已直接存 collab_task（与任务中心同一行），不再有副本，
 * 也就不再有正向同步（副本生成）链路，因此不需要 {@code TaskSyncContext} 防循环标记。
 * 本监听器只负责把任务中心写入的「表示法不同」的列翻译回 CRM 专有列：
 * 九态整型 → CRM 状态文案、1-4 优先级 → 紧要程度文案、参与人 CSV → crm_participants jsonb。
 *
 * <p>bean 名显式指定：PM 模块有同名监听器，默认名 centerTaskSyncBackListener 会与
 * org.flowengine.pm.application.listener.CenterTaskSyncBackListener 冲突导致容器启动失败。
 */
@Slf4j
@Component("crmCenterTaskSyncBackListener")
@RequiredArgsConstructor
public class CenterTaskSyncBackListener {

    private final TaskApplicationService taskApplicationService;

    @EventListener
    public void onTaskSyncBack(TaskSyncBackEvent event) {
        if (event == null || event.getSourceId() == null || !"CRM".equalsIgnoreCase(event.getSource())) {
            return;
        }
        try {
            if ("DELETE".equalsIgnoreCase(event.getAction())) {
                taskApplicationService.applyCenterDelete(event.getSourceId());
            } else {
                taskApplicationService.applyCenterUpdate(event);
            }
        } catch (Exception e) {
            // 回写不改变总表操作结果：CRM 侧写失败只记日志，避免把任务中心的保存整体回滚
            log.error("[TaskSyncBack] 回写 CRM 任务失败: sourceId={}, action={}",
                    event.getSourceId(), event.getAction(), e);
        }
    }
}
