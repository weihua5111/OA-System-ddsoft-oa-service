package org.flowengine.system.service;

import org.flowengine.system.domain.D3AvueConfig;

import java.util.List;
import java.util.Map;

/** AVUE 配置/绑定/数据/字段迁移/自由流/元数据 能力端口。 */
public interface D3AvueConfigActionPort {

    List<D3AvueConfig> query(String status, String bizKey);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated);

    Map<String, Object> act(Long id, String action, String payloadJson);
}
