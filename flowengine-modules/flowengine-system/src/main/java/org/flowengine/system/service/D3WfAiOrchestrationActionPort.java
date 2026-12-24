package org.flowengine.system.service;

import org.flowengine.system.domain.D3WfAiOrchestration;

import java.util.List;
import java.util.Map;

/** 流程 AI 节点、自然语言编排与仿真 能力端口。 */
public interface D3WfAiOrchestrationActionPort {

    List<D3WfAiOrchestration> query(String status, String bizKey);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated);

    Map<String, Object> act(Long id, String action, String payloadJson);
}
