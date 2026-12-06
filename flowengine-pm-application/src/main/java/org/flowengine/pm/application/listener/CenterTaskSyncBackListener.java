package org.flowengine.pm.application.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.event.TaskSyncBackEvent;
import org.flowengine.pm.application.PmTaskApplicationService;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 任务中心反向同步监听器（20261206-chenweihua）。
 *
 * <p>项目任务与任务中心已共用 collab_task 同一行，任务中心改的是总表列，
 * PM 侧需要把 pm_ 扩展列（状态 key、P0-P3、计划日期、负责人姓名等）同步过来，
 * 否则项目任务页会显示旧值。回写只写 PM 列（{@code updatePmOnly}），
 * 不会反向覆盖总表列，因此不存在「总表→PM→总表」循环。
 *
 * <p>bean 名显式指定：CRM 模块有同名监听器，默认名 centerTaskSyncBackListener 会与
 * org.flowengine.crm.application.listener.CenterTaskSyncBackListener 冲突导致容器启动失败。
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
        try {
            if ("DELETE".equalsIgnoreCase(event.getAction())) {
                taskApplicationService.applyCenterDelete(event.getSourceId());
            } else {
                taskApplicationService.applyCenterUpdate(event);
            }
        } catch (Exception e) {
            log.error("[TaskSyncBack] 回写 PM 任务失败: sourceId={}, action={}",
                    event.getSourceId(), event.getAction(), e);
        }
    }
}
