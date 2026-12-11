package org.flowengine.workflow.domain.model.instance;

import java.time.LocalDateTime;

/**
 * 引擎历史流程实例的领域读侧投影（AD-002 第六批，SubmitPostProcessService 注入端口化）。
 *
 * <p><b>为什么存在</b>：{@code FlowableEngineService#getHistoricProcessInstance} 返回
 * {@code org.flowable.engine.history.HistoricProcessInstance}（Flowable 类型，不能漏进 domain）。
 * 应用层调用点只消费「结束时间是否非空」这一个值，故最小投影只带 endTime。
 *
 * <p><b>null 语义</b>：历史实例不存在（或引擎查询异常被引擎服务内部吞掉）时端口返回
 * {@code null}（不是本投影的空实例），与迁移前调用点拿到的
 * {@code HistoricProcessInstance == null} 判断逐字等价。
 *
 * @param endTime 流程结束时间，null 表示尚未结束
 */
public record EngineHistoricProcessInstance(LocalDateTime endTime) {
}