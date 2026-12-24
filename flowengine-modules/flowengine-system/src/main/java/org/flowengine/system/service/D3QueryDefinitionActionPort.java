package org.flowengine.system.service;

import org.flowengine.system.domain.D3QueryDefinition;

import java.util.List;
import java.util.Map;

/** 代码生成/数据查询/报表 能力端口。 */
public interface D3QueryDefinitionActionPort {

    List<D3QueryDefinition> query(String status, String bizKey);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated);

    Map<String, Object> act(Long id, String action, String payloadJson);
}
