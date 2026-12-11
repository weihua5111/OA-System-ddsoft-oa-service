package org.flowengine.workflow.domain.model.task;

import java.time.LocalDateTime;

/**
 * 引擎历史任务的领域读侧投影（AD-002 第六批，ProcessInfoApplicationService 注入端口化）。
 *
 * <p><b>为什么存在</b>：{@code FlowableEngineService#listHistoricTasks} 返回
 * {@code org.flowable.task.api.history.HistoricTaskInstance}（Flowable 类型，不能漏进 domain）。
 * 应用层调用点只消费四个值：任务定义 Key、办理人、开始/结束时间，
 * 故按最小投影收敛。与 {@link EngineTask}（运行时任务三字段 + 名称/实例 ID）
 * 投影列集不同，刻意分立。
 *
 * <p><b>时间口径</b>：引擎侧为 {@code java.util.Date}，适配器按
 * {@code LocalDateTime.ofInstant(d.toInstant(), ZoneId.systemDefault())} 转换——
 * 与迁移前应用层私有 {@code toLocalDateTime} 逐字同一口径，null 原样保留。
 *
 * @param taskDefinitionKey 任务定义 Key（业务侧步骤 ID）
 * @param assignee          任务办理人，可为 null
 * @param startTime         任务创建（到达）时间，可为 null
 * @param endTime           任务完成时间，null 表示尚未完成
 */
public record EngineHistoricTask(String taskDefinitionKey, String assignee,
                                 LocalDateTime startTime, LocalDateTime endTime) {
}