package org.flowengine.system.service;

import org.flowengine.system.domain.D3SuperFormInstance;

import java.util.List;
import java.util.Map;

/** SuperForm 配置/实例/协作/记录/表格 能力端口。 */
public interface D3SuperFormInstanceActionPort {

    List<D3SuperFormInstance> query(String status, String bizKey);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated);

    Map<String, Object> act(Long id, String action, String payloadJson);
}
