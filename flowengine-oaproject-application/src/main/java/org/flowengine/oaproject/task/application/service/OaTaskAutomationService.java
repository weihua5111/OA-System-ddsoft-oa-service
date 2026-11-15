package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAutomationPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;

import java.util.List;
import java.util.Map;

/**
 * 自动化规则引擎（P2-12：触发器→动作）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskAutomationService {

    List<CollabTaskAutomationPO> list(Long projectId);

    Long save(CollabTaskAutomationPO po, Long userId);

    void delete(Long id);

    /**
     * 任务事件触发执行。
     *
     * @param task      目标任务
     * @param eventType status_change / created / due
     * @param context   事件上下文（status_change 含 from/to）
     */
    void onTaskEvent(CollabTaskPO task, String eventType, Map<String, Object> context);

    /** 执行日志（规则维度） */
    List<Map<String, Object>> logs(Long ruleId, int limit);
}