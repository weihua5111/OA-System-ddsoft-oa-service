package org.flowengine.workflow.domain.model.instance;

/**
 * 引擎启动流程实例的领域投影（第九批端口化）。
 * <p>
 * 只承载外部发起链路消费的实例 ID 一个组件：原调用方拿到
 * {@code org.flowable.engine.runtime.ProcessInstance} 后仅读 {@code getId()}，
 * 且以「对象是否为 null」区分引擎启动成功/失败——投影对象本身的
 * null/非 null 语义与引擎返回对象一一对应，不得退化成裸 String
 * （那会把「实例对象非 null 但 id 为 null」的边界语义改掉）。
 *
 * @param id 引擎流程实例 ID
 */
public record EngineProcessInstance(String id) {
}