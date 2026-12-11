package org.flowengine.workflow.domain.model.instance;

import java.time.LocalDateTime;

/**
 * 引擎历史活动的领域读侧投影（AD-002 第六批，ProcessInfoApplicationService 注入端口化）。
 *
 * <p><b>为什么存在</b>：{@code FlowableEngineService#listAllHistoricActivities} 返回
 * {@code org.flowable.engine.history.HistoricActivityInstance}，那是 Flowable 的类型，
 * 不能漏进 domain。应用层调用点只消费五个值：活动 ID、活动类型、活动名、开始/结束时间，
 * 故按「返回类型一律用领域语义」的端口惯例收敛为本投影。
 *
 * <p><b>时间口径</b>：引擎侧为 {@code java.util.Date}，适配器按
 * {@code LocalDateTime.ofInstant(d.toInstant(), ZoneId.systemDefault())} 转换——
 * 与迁移前应用层私有 {@code toLocalDateTime} 逐字同一口径，null 原样保留。
 *
 * @param activityId   活动 ID（{@code HistoricActivityInstance.getActivityId()}）
 * @param activityType 活动类型（userTask / startEvent / endEvent / gateway 等）
 * @param activityName 活动名称，可为 null
 * @param startTime    活动开始时间，可为 null
 * @param endTime      活动结束时间，null 表示尚未结束
 */
public record EngineHistoricActivity(String activityId, String activityType, String activityName,
                                     LocalDateTime startTime, LocalDateTime endTime) {
}