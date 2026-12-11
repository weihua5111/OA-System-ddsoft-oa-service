package org.flowengine.workflow.domain.model.definition;

/**
 * 引擎流程定义的领域读侧投影（AD-002 第八批，TaskNextStepService 注入端口化）。
 *
 * <p><b>为什么存在</b>：{@code FlowableEngineService#getProcessDefinition} 返回
 * {@code org.flowable.engine.repository.ProcessDefinition}，那是 Flowable 的类型，
 * 不能漏进 domain（domain 模块没有 flowable 依赖）。应用层调用点
 * （TaskNextStepService.getNextSteps 的 procKey 补齐分支）只消费 {@code getKey()}
 * 与「定义是否存在」两个信息，故按「返回类型一律用领域语义」的端口惯例
 * 收敛为本最小投影，由 {@code FlowableEngineGatewayAdapter} 负责逐字段转换。
 *
 * <p><b>null 语义</b>：定义不存在时端口返回 {@code null}（不是本投影的空实例），
 * 与迁移前调用点拿到的 {@code ProcessDefinition == null} 判断逐字等价；
 * 「定义存在但 key 为 null」时 {@link #key()} 为 null，两种情况不可混淆。
 *
 * @param key 流程定义 key（{@code ProcessDefinition.getKey()}），可为 null
 */
public record EngineProcessDefinition(String key) {
}