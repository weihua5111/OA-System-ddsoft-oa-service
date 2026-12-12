package org.flowengine.workflow.domain.model.definition;

/**
 * 引擎最新部署定义的领域投影（第九批端口化）。
 * <p>
 * 承载 BPMN 编辑器发布后版本同步链路消费的两个组件：定义 key 与版本号。
 * 与 {@link EngineProcessDefinition}（仅 key，按定义 ID 查）刻意分立：
 * 本投影按 deploymentId + latestVersion 查询，消费方还要读 version。
 *
 * @param key     流程定义 Key
 * @param version Flowable 定义版本号
 */
public record EngineDeployedDefinition(String key, Integer version) {
}