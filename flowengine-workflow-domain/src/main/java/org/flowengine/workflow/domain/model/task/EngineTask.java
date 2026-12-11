package org.flowengine.workflow.domain.model.task;

/**
 * 引擎任务的领域读侧投影（AD-002 第二批，执行/转交服务注入端口化）。
 *
 * <p><b>为什么存在</b>：{@code FlowableEngineService#getTaskById} /
 * {@code listActiveTasksByInstanceId} 返回 {@code org.flowable.task.api.Task}，
 * 那是 Flowable 的类型，不能漏进 domain（domain 模块没有 flowable 依赖）。
 * 应用层调用点只消费三个值：任务 ID、任务定义 Key（业务侧 stepId）、办理人，
 * 故按「返回类型一律用领域语义」的端口惯例收敛为本投影，
 * 由 {@code FlowableEngineGatewayAdapter} 负责 Task → EngineTask 的逐字段转换。
 *
 * <p><b>null 语义</b>：任务不存在时端口返回 {@code null}（不是本投影的空实例），
 * 与迁移前调用点拿到的 {@code Task == null} 判断逐字等价；
 * 「任务存在但无办理人」时 {@link #assignee()} 为 null，两种情况不可混淆。
 *
 * @param taskId   引擎任务 ID（{@code Task.getId()}）
 * @param stepId   任务定义 Key（{@code Task.getTaskDefinitionKey()}，业务侧步骤 ID）
 * @param assignee 任务办理人（{@code Task.getAssignee()}），可为 null
 */
public record EngineTask(String taskId, String stepId, String assignee) {
}