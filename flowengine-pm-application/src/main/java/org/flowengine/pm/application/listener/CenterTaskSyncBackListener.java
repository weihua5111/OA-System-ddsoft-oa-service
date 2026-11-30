package org.flowengine.pm.application.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.event.TaskSyncBackEvent;
import org.flowengine.common.core.domain.event.TaskSyncContext;
import org.flowengine.pm.application.PmTaskApplicationService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 任务中心反向同步监听器（20261130-chenweihua）。
 *
 * <p>工作台编辑/删除 collab_task 中的项目任务副本时，把变更写回 pm_task。
 * 回写期间设置 {@link TaskSyncContext} 标记，PM 自己的 publishSync 会跳过，
 * 防止「总表→PM→总表」无限循环。
 *
 * <p>bean 名显式指定：CRM 模块有同名监听器，默认名 centerTaskSyncBackListener 会与
 * org.flowengine.crm.application.listener.CenterTaskSyncBackListener 冲突导致容器启动失败。</p>
 */
@Slf4j
@Component("pmCenterTaskSyncBackListener")
@RequiredArgsConstructor
public class CenterTaskSyncBackListener {

    private final PmTaskApplicationService taskApplicationService;

    @EventListener
    public void onTaskSyncBack(TaskSyncBackEvent event) {
        if (event == null || event.getSourceId() == null || !"PM".equalsIgnoreCase(event.getSource())) {
            return;
        }
        TaskSyncContext.setBackSync(true);
        try {
            if ("DELETE".equalsIgnoreCase(event.getAction())) {
                taskApplicationService.applyCenterDelete(event.getSourceId());
            } else {
                taskApplicationService.applyCenterUpdate(event);
            }
        } catch (Exception e) {
            log.error("[TaskSyncBack] 回写 PM 任务失败: sourceId={}, action={}",
                    event.getSourceId(), event.getAction(), e);
        } finally {
            TaskSyncContext.clear();
        }
    }
}
